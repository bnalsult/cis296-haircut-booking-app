package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import model.BlockPolicy;
import model.Shift;
import model.TimeSlot;

/** Manages the periods each barber works. A barber's shifts never overlap each other. */
public class ShiftDAO {

    /**
     * Adds a shift. Returns false (and adds nothing) if it overlaps one of the barber's existing shifts.
     * Shifts that merely touch (one ends when the next starts) are allowed.
     */
    public boolean add(int barberId, LocalDateTime start, LocalDateTime end) throws SQLException {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Shift end must be after its start");
        }
        if (!BlockPolicy.isOnGrid(start) || !BlockPolicy.isOnGrid(end)) {
            throw new IllegalArgumentException("Shift times must fall on 15-minute marks (:00, :15, :30, :45)");
        }
        // One statement, so the overlap check and the insert can't be separated by another writer.
        String sql = """
            INSERT INTO barber_shifts (barber_id, start_time, end_time)
            SELECT ?, ?, ?
            WHERE NOT EXISTS (
                SELECT 1 FROM barber_shifts
                WHERE barber_id = ? AND start_time < ? AND end_time > ?
            )
            """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, barberId);
            stmt.setString(2, DbUtil.fmt(start));
            stmt.setString(3, DbUtil.fmt(end));
            stmt.setInt(4, barberId);
            stmt.setString(5, DbUtil.fmt(end));
            stmt.setString(6, DbUtil.fmt(start));
            return stmt.executeUpdate() > 0;
        }
    }

    /** Shifts that overlap the given date, earliest first. */
    public List<Shift> findForBarber(int barberId, LocalDate date) throws SQLException {
        String sql = """
            SELECT id, barber_id, start_time, end_time FROM barber_shifts
            WHERE barber_id = ? AND start_time < ? AND end_time > ?
            ORDER BY start_time
            """;
        List<Shift> shifts = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, barberId);
            stmt.setString(2, DbUtil.fmt(date.plusDays(1).atStartOfDay()));
            stmt.setString(3, DbUtil.fmt(date.atStartOfDay()));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    shifts.add(new Shift(
                            rs.getInt("id"),
                            rs.getInt("barber_id"),
                            LocalDateTime.parse(rs.getString("start_time")),
                            LocalDateTime.parse(rs.getString("end_time"))));
                }
            }
        }
        return shifts;
    }

    /**
     * Removes a shift. Returns false if it doesn't exist or if customers already have
     * appointments inside it (cancel those first so nobody is left with a booking and no barber).
     */
    public boolean remove(int shiftId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            DbUtil.begin(conn);
            try {
                int barberId;
                TimeSlot span;
                try (PreparedStatement stmt = conn.prepareStatement(
                        "SELECT barber_id, start_time, end_time FROM barber_shifts WHERE id = ?")) {
                    stmt.setInt(1, shiftId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            DbUtil.rollback(conn);
                            return false;
                        }
                        barberId = rs.getInt("barber_id");
                        span = new TimeSlot(LocalDateTime.parse(rs.getString("start_time")),
                                            LocalDateTime.parse(rs.getString("end_time")));
                    }
                }

                if (!AvailabilityDAO.occupiedBetween(conn, barberId, span.start(), span.end()).isEmpty()) {
                    DbUtil.rollback(conn);
                    return false;
                }

                try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM barber_shifts WHERE id = ?")) {
                    stmt.setInt(1, shiftId);
                    stmt.executeUpdate();
                }
                DbUtil.commit(conn);
                return true;
            } catch (SQLException | RuntimeException e) {
                DbUtil.rollback(conn);
                throw e;
            }
        }
    }
}
