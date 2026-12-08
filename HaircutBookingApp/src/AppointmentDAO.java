package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import model.Appointment;
import model.BookingResult;
import model.Reward;
import model.RewardPolicy;
import model.Service;
import model.TimeSlot;

public class AppointmentDAO {

    private final RewardDAO rewardDAO = new RewardDAO();
    private final ServiceDAO serviceDAO = new ServiceDAO();
    private final CustomerDAO customerDAO = new CustomerDAO();

    /** Books without using a reward. */
    public boolean save(Appointment appointment) throws SQLException {
        return save(appointment, null) == BookingResult.BOOKED;
    }

    /**
     * Books an appointment, optionally redeeming a reward from the catalog (rewardId = null for none).
     *
     * A customer can only have one upcoming (confirmed, not yet finished) appointment at a time.
     * The appointment must start on a 15-minute mark, fit entirely inside one of the barber's shifts and must not overlap any
     * appointment already booked with that barber. The check and the insert happen in one write
     * transaction, so two customers can never take the same time. Points are only spent if the
     * booking goes through.
     */
    public BookingResult save(Appointment appointment, Integer rewardId) throws SQLException {
        return book(appointment, rewardId, null, false);
    }

    /**
     * Books like {@link #save(Appointment, Integer)}, but also makes sure the customer has an email on file
     * so they can be sent reminders. If they already have one, {@code email} is ignored (use
     * CustomerDAO.setEmail to change it). If they have none, it must be a valid address, which is saved
     * together with the booking. Returns EMAIL_REQUIRED or INVALID_EMAIL, and books nothing, otherwise.
     * 
     * Gen-AI Usage:
     *     AI was used to create this comment.
     */
    public BookingResult save(Appointment appointment, Integer rewardId, String email) throws SQLException {
        return book(appointment, rewardId, email, true);
    }

    private BookingResult book(Appointment appointment, Integer rewardId, String email,
                               boolean requireEmail) throws SQLException {

        // Moved the whole method body into a try-with-resources block to ensure the connection is closed properly.
        try (Connection conn = DatabaseConnection.getConnection()) {
            DbUtil.begin(conn);
            try {
                Service service = serviceDAO.findById(conn, appointment.getServiceId());
                if (service == null) {
                    throw new IllegalArgumentException("Unknown service id: " + appointment.getServiceId());
                }

                String customer = appointment.getCustomerName();
                if (findUpcoming(conn, customer).isPresent()) {
                    DbUtil.rollback(conn);
                    return BookingResult.ALREADY_HAS_APPOINTMENT;
                }

                // Every customer gets a row in the customers table (email still empty if unknown).
                customerDAO.ensureExists(conn, customer);
                if (requireEmail && customerDAO.findEmail(conn, customer).isEmpty()) {
                    if (email == null || email.isBlank()) {
                        DbUtil.rollback(conn);
                        return BookingResult.EMAIL_REQUIRED;
                    }
                    if (!customerDAO.setEmail(conn, customer, email)) {
                        DbUtil.rollback(conn);
                        return BookingResult.INVALID_EMAIL;
                    }
                }

                LocalDateTime start = appointment.getAppointmentTime();
                TimeSlot wanted = new TimeSlot(start, start.plusMinutes(service.getDurationMinutes()));
                Optional<BookingResult> unavailable =
                        AvailabilityDAO.checkBookable(conn, appointment.getBarberId(), wanted);
                if (unavailable.isPresent()) {
                    DbUtil.rollback(conn);
                    return unavailable.get();
                }

                double price = service.getPrice();
                int pointsSpent = 0;

                if (rewardId != null) {
                    Reward reward = rewardDAO.findById(conn, rewardId);
                    Optional<BookingResult> problem = RewardPolicy.checkRedeemable(
                            reward,
                            rewardDAO.getPoints(conn, customer),
                            rewardDAO.getLifetimeVisits(conn, customer),
                            appointment.getServiceId());
                    if (problem.isPresent()) {
                        DbUtil.rollback(conn);
                        return problem.get();
                    }
                    if (!rewardDAO.spendPoints(conn, customer, reward.getPointsCost())) {
                        DbUtil.rollback(conn);
                        return BookingResult.NOT_ENOUGH_POINTS;
                    }
                    pointsSpent = reward.getPointsCost();
                    price = reward.priceFor(price);
                }

                appointment.setRewardId(rewardId);
                appointment.setPointsSpent(pointsSpent);
                appointment.setFinalPrice(price);

                String sql = """
                    INSERT INTO appointments
                        (customer_name, barber_id, service_id, appointment_time, status, reward_id, points_spent, final_price)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """;
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, customer);
                    stmt.setInt(2, appointment.getBarberId());
                    stmt.setInt(3, appointment.getServiceId());
                    stmt.setString(4, DbUtil.fmt(start));
                    stmt.setString(5, appointment.getStatus());
                    if (rewardId == null) {
                        stmt.setNull(6, Types.INTEGER);
                    } else {
                        stmt.setInt(6, rewardId);
                    }
                    stmt.setInt(7, pointsSpent);
                    stmt.setDouble(8, price);
                    stmt.executeUpdate();
                }

                DbUtil.commit(conn);
                return BookingResult.BOOKED;
            } catch (SQLException | RuntimeException e) {
                DbUtil.rollback(conn);
                throw e;
            }
        }
    }

    /** Moves an appointment to a new time with the same barber. See the full version below. */
    public BookingResult reschedule(int appointmentId, String customerName, LocalDateTime newStart) throws SQLException {
        return reschedule(appointmentId, customerName, null, newStart);
    }

    /**
     * Moves a customer's appointment to a new time, and optionally to a different barber
     * (newBarberId = null keeps the current barber). The service, price and any reward used stay the same.
     *
     * The move is all-or-nothing: the new time goes through the same checks as a new booking
     * (15-minute mark, not in the past, inside a shift, not overlapping anyone else), and if any check
     * fails the appointment stays exactly where it was. The appointment's own old time is ignored
     * during the checks, so it can move by 15 minutes even though the two times overlap.
     *
     * Only the customer's own CONFIRMED appointment that hasn't started yet can be moved.
     * A reminder email already sent for the old time is forgotten, so the new time gets its own reminder.
     */
    public BookingResult reschedule(int appointmentId, String customerName, Integer newBarberId,
                                    LocalDateTime newStart) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            DbUtil.begin(conn);
            try {
                String selectSql = """
                    SELECT a.barber_id, a.appointment_time, a.status, s.duration_minutes
                    FROM appointments a JOIN services s ON s.id = a.service_id
                    WHERE a.id = ? AND LOWER(TRIM(a.customer_name)) = LOWER(TRIM(?))
                    """;
                int currentBarberId;
                LocalDateTime currentStart;
                int durationMinutes;
                try (PreparedStatement stmt = conn.prepareStatement(selectSql)) {
                    stmt.setInt(1, appointmentId);
                    stmt.setString(2, customerName);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            DbUtil.rollback(conn);
                            return BookingResult.APPOINTMENT_NOT_FOUND;
                        }
                        if (!"CONFIRMED".equals(rs.getString("status"))
                                || !LocalDateTime.parse(rs.getString("appointment_time")).isAfter(LocalDateTime.now())) {
                            DbUtil.rollback(conn);
                            return BookingResult.NOT_RESCHEDULABLE;
                        }
                        currentBarberId = rs.getInt("barber_id");
                        currentStart = LocalDateTime.parse(rs.getString("appointment_time"));
                        durationMinutes = rs.getInt("duration_minutes");
                    }
                }

                int barberId = newBarberId == null ? currentBarberId : newBarberId;
                if (barberId == currentBarberId && DbUtil.fmt(newStart).equals(DbUtil.fmt(currentStart))) {
                    DbUtil.rollback(conn);
                    return BookingResult.NO_CHANGE;
                }

                TimeSlot wanted = new TimeSlot(newStart, newStart.plusMinutes(durationMinutes));
                Optional<BookingResult> problem = AvailabilityDAO.checkBookable(conn, barberId, wanted, appointmentId);
                if (problem.isPresent()) {
                    DbUtil.rollback(conn);
                    return problem.get();
                }

                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE appointments SET barber_id = ?, appointment_time = ?, reminder_sent_at = NULL WHERE id = ?")) {
                    stmt.setInt(1, barberId);
                    stmt.setString(2, DbUtil.fmt(newStart));
                    stmt.setInt(3, appointmentId);
                    stmt.executeUpdate();
                }

                DbUtil.commit(conn);
                return BookingResult.RESCHEDULED;
            } catch (SQLException | RuntimeException e) {
                DbUtil.rollback(conn);
                throw e;
            }
        }
    }

    public List<Appointment> findAll() throws SQLException {
        List<Appointment> appointments = new ArrayList<>();
        String sql = """
            SELECT id, customer_name, barber_id, service_id, appointment_time, status, reward_id, points_spent, final_price
            FROM appointments
            ORDER BY appointment_time
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                appointments.add(mapAppointment(rs));
            }
        }
        return appointments;
    }

    /**
     * Changes an appointment's status. Only CONFIRMED appointments can change.
     * COMPLETED earns points per RewardPolicy; CANCELLED refunds the points that were spent on a
     * reward for that appointment and frees the barber's time for other customers.
     * Returns false if nothing was changed.
     */
    public boolean updateStatus(int appointmentId, String status) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            DbUtil.begin(conn);
            try {
                String customerName;
                int pointsSpent;
                double amountPaid;
                String selectSql = """
                    SELECT a.customer_name, a.status, a.points_spent, COALESCE(a.final_price, s.price) AS paid
                    FROM appointments a JOIN services s ON s.id = a.service_id
                    WHERE a.id = ?
                    """;
                try (PreparedStatement stmt = conn.prepareStatement(selectSql)) {
                    stmt.setInt(1, appointmentId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next() || !"CONFIRMED".equals(rs.getString("status"))) {
                            DbUtil.rollback(conn);
                            return false;
                        }
                        customerName = rs.getString("customer_name");
                        pointsSpent = rs.getInt("points_spent");
                        amountPaid = rs.getDouble("paid");
                    }
                }

                try (PreparedStatement stmt = conn.prepareStatement("UPDATE appointments SET status = ? WHERE id = ?")) {
                    stmt.setString(1, status);
                    stmt.setInt(2, appointmentId);
                    stmt.executeUpdate();
                }

                if ("COMPLETED".equals(status)) {
                    rewardDAO.addPoints(conn, customerName, RewardPolicy.pointsEarned(amountPaid));
                } else if ("CANCELLED".equals(status) && pointsSpent > 0) {
                    rewardDAO.addPoints(conn, customerName, pointsSpent);
                }

                DbUtil.commit(conn);
                return true;
            } catch (SQLException | RuntimeException e) {
                DbUtil.rollback(conn);
                throw e;
            }
        }
    }

    /**
     * The customer's upcoming appointment, if any: CONFIRMED and not finished yet. Names are matched
     * ignoring case and surrounding spaces, so "Alice" and " alice" are the same person here.
     */
    public Optional<Appointment> findUpcomingFor(String customerName) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return findUpcoming(conn, customerName);
        }
    }

    private Optional<Appointment> findUpcoming(Connection conn, String customerName) throws SQLException {
        // An appointment that started up to a day ago might still be running, so look back a day,
        // then keep only the ones whose end time is still in the future.
        String sql = """
            SELECT a.id, a.customer_name, a.barber_id, a.service_id, a.appointment_time, a.status,
                   a.reward_id, a.points_spent, a.final_price, s.duration_minutes
            FROM appointments a JOIN services s ON s.id = a.service_id
            WHERE LOWER(TRIM(a.customer_name)) = LOWER(TRIM(?))
              AND a.status = 'CONFIRMED'
              AND a.appointment_time >= ?
            ORDER BY a.appointment_time
            """;
        LocalDateTime now = LocalDateTime.now();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, customerName);
            stmt.setString(2, DbUtil.fmt(now.minusDays(1)));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Appointment appointment = mapAppointment(rs);
                    LocalDateTime end = appointment.getAppointmentTime().plusMinutes(rs.getInt("duration_minutes"));
                    if (end.isAfter(now)) {
                        return Optional.of(appointment);
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static Appointment mapAppointment(ResultSet rs) throws SQLException {
        int rewardId = rs.getInt("reward_id");
        Integer rewardIdOrNull = rs.wasNull() ? null : rewardId;
        double finalPrice = rs.getDouble("final_price");
        Double finalPriceOrNull = rs.wasNull() ? null : finalPrice;
        return new Appointment(
                rs.getInt("id"),
                rs.getString("customer_name"),
                rs.getInt("barber_id"),
                rs.getInt("service_id"),
                LocalDateTime.parse(rs.getString("appointment_time")),
                rs.getString("status"),
                rewardIdOrNull,
                rs.getInt("points_spent"),
                finalPriceOrNull
        );
    }
}