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

public class AppointmentDAO {

    private final RewardDAO rewardDAO = new RewardDAO();

    public boolean hasConflict(int barberId, LocalDateTime appointmentTime) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return hasConflict(conn, barberId, appointmentTime);
        }
    }

    private boolean hasConflict(Connection conn, int barberId, LocalDateTime appointmentTime) throws SQLException {
        String sql = """
            SELECT COUNT(*)
            FROM appointments
            WHERE barber_id = ?
              AND appointment_time = ?
              AND status = 'CONFIRMED'
            """;

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, barberId);
            stmt.setString(2, appointmentTime.toString());

            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    /** Books without using a reward. */
    public boolean save(Appointment appointment) throws SQLException {
        return save(appointment, null) == BookingResult.BOOKED;
    }

    /**
     * Books an appointment, optionally redeeming a reward from the catalog (rewardId = null for none).
     * Every reward requirement is checked, and points are spent, in the same transaction as the
     * booking, so points are never spent on a booking that didn't go through.
     */
    public BookingResult save(Appointment appointment, Integer rewardId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (hasConflict(conn, appointment.getBarberId(), appointment.getAppointmentTime())) {
                    conn.rollback();
                    return BookingResult.SLOT_TAKEN;
                }

                double price = servicePrice(conn, appointment.getServiceId());
                String customer = appointment.getCustomerName();
                int pointsSpent = 0;

                if (rewardId != null) {
                    Reward reward = rewardDAO.findById(conn, rewardId);
                    Optional<BookingResult> problem = RewardPolicy.checkRedeemable(
                            reward,
                            rewardDAO.getPoints(conn, customer),
                            rewardDAO.getLifetimeVisits(conn, customer),
                            appointment.getServiceId());
                    if (problem.isPresent()) {
                        conn.rollback();
                        return problem.get();
                    }
                    if (!rewardDAO.spendPoints(conn, customer, reward.getPointsCost())) {
                        conn.rollback();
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
                    stmt.setString(4, appointment.getAppointmentTime().toString());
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

                conn.commit();
                return BookingResult.BOOKED;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    private double servicePrice(Connection conn, int serviceId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("SELECT price FROM services WHERE id = ?")) {
            stmt.setInt(1, serviceId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Unknown service id: " + serviceId);
                }
                return rs.getDouble("price");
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
                int rewardId = rs.getInt("reward_id");
                Integer rewardIdOrNull = rs.wasNull() ? null : rewardId;
                double finalPrice = rs.getDouble("final_price");
                Double finalPriceOrNull = rs.wasNull() ? null : finalPrice;
                appointments.add(new Appointment(
                        rs.getInt("id"),
                        rs.getString("customer_name"),
                        rs.getInt("barber_id"),
                        rs.getInt("service_id"),
                        LocalDateTime.parse(rs.getString("appointment_time")),
                        rs.getString("status"),
                        rewardIdOrNull,
                        rs.getInt("points_spent"),
                        finalPriceOrNull
                ));
            }
        }
        return appointments;
    }

    /**
     * Changes an appointment's status. Only CONFIRMED appointments can change.
     * COMPLETED earns points per RewardPolicy; CANCELLED refunds the points that
     * were spent on a reward for that appointment. Returns false if nothing was changed.
     */
    public boolean updateStatus(int appointmentId, String status) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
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
                            conn.rollback();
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

                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }
}
