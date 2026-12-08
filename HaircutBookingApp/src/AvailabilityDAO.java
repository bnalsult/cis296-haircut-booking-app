package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import model.BlockPolicy;
import model.BookingResult;
import model.Service;
import model.TimeSlot;

/**
 * A barber's availability is their shifts minus the time already taken by appointments.
 * Appointments that are CONFIRMED or COMPLETED take up time; CANCELLED ones free it again.
 * 
 * Gen-AI Usage:
 *     AI was used to create this class to integrate with the database and allow for shift management for barbers.
 */
public class AvailabilityDAO {
    /** Start times offered to customers are this many minutes apart within a free block. */
    public static final int STEP_MINUTES = BlockPolicy.STEP_MINUTES;

    private final ServiceDAO serviceDAO = new ServiceDAO();

    // ---------- Public API for the booking screen ----------

    /** The barber's free blocks on a date: shift time not yet taken, and not in the past. */
    public List<TimeSlot> findFreeBlocks(int barberId, LocalDate date) throws SQLException {
        return findFreeBlocks(barberId, date, null);
    }

    /**
     * Same, but pretending the given appointment isn't there. Use this on the reschedule screen so the
     * customer's own current time shows as available (it will be freed when they move).
     */
    public List<TimeSlot> findFreeBlocks(int barberId, LocalDate date, Integer ignoreAppointmentId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return freeBlocks(conn, barberId, date, ignoreAppointmentId);
        }
    }

    /** Start times a customer can choose for the given service on a date. */
    public List<LocalDateTime> findOpenStartTimes(int barberId, int serviceId, LocalDate date) throws SQLException {
        return findOpenStartTimes(barberId, serviceId, date, null);
    }

    /** Same, but ignoring one appointment, for the reschedule screen. */
    public List<LocalDateTime> findOpenStartTimes(int barberId, int serviceId, LocalDate date,
                                                  Integer ignoreAppointmentId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            Service service = serviceDAO.findById(conn, serviceId);
            if (service == null) {
                throw new IllegalArgumentException("Unknown service id: " + serviceId);
            }
            int minutes = service.getDurationMinutes();

            List<LocalDateTime> starts = new ArrayList<>();
            for (TimeSlot block : freeBlocks(conn, barberId, date, ignoreAppointmentId)) {
                for (LocalDateTime t = block.start();
                     !t.plusMinutes(minutes).isAfter(block.end());
                     t = t.plusMinutes(STEP_MINUTES)) {
                    if (t.toLocalDate().equals(date)) {
                        starts.add(t);
                    }
                }
            }
            return starts;
        }
    }

    // ---------- Package-private: used inside AppointmentDAO / ShiftDAO transactions ----------

    /** Why {@code wanted} can't be booked with this barber, or empty if it can. */
    static Optional<BookingResult> checkBookable(Connection conn, int barberId, TimeSlot wanted) throws SQLException {
        return checkBookable(conn, barberId, wanted, null);
    }

    /** Same, ignoring one appointment (the one being rescheduled). */
    static Optional<BookingResult> checkBookable(Connection conn, int barberId, TimeSlot wanted,
                                                 Integer ignoreAppointmentId) throws SQLException {
        if (!BlockPolicy.isOnGrid(wanted.start())) {
            return Optional.of(BookingResult.INVALID_START_TIME);
        }
        if (wanted.start().isBefore(LocalDateTime.now())) {
            return Optional.of(BookingResult.IN_THE_PAST);
        }

        boolean insideShift = shiftsOverlapping(conn, barberId, wanted.start(), wanted.end())
                .stream().anyMatch(shift -> shift.contains(wanted));
        if (!insideShift) {
            return Optional.of(BookingResult.OUTSIDE_SHIFT);
        }

        boolean taken = occupiedBetween(conn, barberId, wanted.start(), wanted.end(), ignoreAppointmentId)
                .stream().anyMatch(wanted::overlaps);
        if (taken) {
            return Optional.of(BookingResult.SLOT_TAKEN);
        }
        return Optional.empty();
    }

    static List<TimeSlot> shiftsOverlapping(Connection conn, int barberId, LocalDateTime from, LocalDateTime to) throws SQLException {
        String sql = """
            SELECT start_time, end_time FROM barber_shifts
            WHERE barber_id = ? AND start_time < ? AND end_time > ?
            ORDER BY start_time
            """;
        List<TimeSlot> shifts = new ArrayList<>();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, barberId);
            stmt.setString(2, DbUtil.fmt(to));
            stmt.setString(3, DbUtil.fmt(from));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    shifts.add(new TimeSlot(LocalDateTime.parse(rs.getString("start_time")),
                                            LocalDateTime.parse(rs.getString("end_time"))));
                }
            }
        }
        return shifts;
    }

    /** Time ranges taken by the barber's appointments that overlap [from, to), sorted by start. */
    static List<TimeSlot> occupiedBetween(Connection conn, int barberId, LocalDateTime from, LocalDateTime to) throws SQLException {
        return occupiedBetween(conn, barberId, from, to, null);
    }

    static List<TimeSlot> occupiedBetween(Connection conn, int barberId, LocalDateTime from, LocalDateTime to,
                                          Integer ignoreAppointmentId) throws SQLException {
        // An appointment starting up to a day before 'from' could still run into the window.
        String sql = """
            SELECT a.appointment_time, s.duration_minutes
            FROM appointments a JOIN services s ON s.id = a.service_id
            WHERE a.barber_id = ?
              AND a.status IN ('CONFIRMED', 'COMPLETED')
              AND a.appointment_time >= ? AND a.appointment_time < ?
              AND (? IS NULL OR a.id <> ?)
            ORDER BY a.appointment_time
            """;
        TimeSlot window = new TimeSlot(from, to);
        List<TimeSlot> occupied = new ArrayList<>();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, barberId);
            stmt.setString(2, DbUtil.fmt(from.minusDays(1)));
            stmt.setString(3, DbUtil.fmt(to));
            if (ignoreAppointmentId == null) {
                stmt.setNull(4, java.sql.Types.INTEGER);
                stmt.setNull(5, java.sql.Types.INTEGER);
            } else {
                stmt.setInt(4, ignoreAppointmentId);
                stmt.setInt(5, ignoreAppointmentId);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    LocalDateTime start = LocalDateTime.parse(rs.getString("appointment_time"));
                    TimeSlot slot = new TimeSlot(start, start.plusMinutes(rs.getInt("duration_minutes")));
                    if (slot.overlaps(window)) {
                        occupied.add(slot);
                    }
                }
            }
        }
        return occupied;
    }

    // ---------- Internals ----------

    private List<TimeSlot> freeBlocks(Connection conn, int barberId, LocalDate date,
                                      Integer ignoreAppointmentId) throws SQLException {
        LocalDateTime dayStart = date.atStartOfDay();
        List<TimeSlot> shifts = shiftsOverlapping(conn, barberId, dayStart, dayStart.plusDays(1));
        if (shifts.isEmpty()) {
            return List.of();
        }

        LocalDateTime from = shifts.stream().map(TimeSlot::start).min(LocalDateTime::compareTo).get();
        LocalDateTime to = shifts.stream().map(TimeSlot::end).max(LocalDateTime::compareTo).get();
        List<TimeSlot> occupied = occupiedBetween(conn, barberId, from, to, ignoreAppointmentId);
        LocalDateTime earliest = roundUpToStep(LocalDateTime.now());

        List<TimeSlot> free = new ArrayList<>();
        for (TimeSlot shift : shifts) {
            LocalDateTime cursor = shift.start();
            for (TimeSlot busy : occupied) {
                if (!busy.overlaps(shift)) {
                    continue;
                }
                if (busy.start().isAfter(cursor)) {
                    addBlock(free, cursor, busy.start(), earliest);
                }
                if (busy.end().isAfter(cursor)) {
                    cursor = busy.end();
                }
            }
            addBlock(free, cursor, shift.end(), earliest);
        }
        return free;
    }

    /** Adds [start, end) to the list, skipping any part before 'earliest'. */
    private static void addBlock(List<TimeSlot> blocks, LocalDateTime start, LocalDateTime end, LocalDateTime earliest) {
        LocalDateTime clippedStart = start.isBefore(earliest) ? earliest : start;
        if (clippedStart.isBefore(end)) {
            blocks.add(new TimeSlot(clippedStart, end));
        }
    }

    private static LocalDateTime roundUpToStep(LocalDateTime time) {
        LocalDateTime t = time.truncatedTo(ChronoUnit.MINUTES);
        if (t.isBefore(time)) {
            t = t.plusMinutes(1);
        }
        int remainder = t.getMinute() % STEP_MINUTES;
        return remainder == 0 ? t : t.plusMinutes(STEP_MINUTES - remainder);
    }
}
