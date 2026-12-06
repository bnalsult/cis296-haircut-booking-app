package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import model.DueReminder;

/** Finds appointments that need a reminder and records that one has been sent. */
public class ReminderDAO {
    private final CustomerDAO customerDAO = new CustomerDAO();

    /**
     * Confirmed appointments that start within the next {@code leadMinutes} (and haven't started),
     * haven't been reminded yet, and whose customer has an email. Appointments for customers
     * without an email are left alone so they get a reminder as soon as an email is added.
     */
    public List<DueReminder> findDue(LocalDateTime now, int leadMinutes) throws SQLException {
        String sql = """
            SELECT a.id, a.customer_name, a.appointment_time, b.name AS barber_name,
                   s.title, s.duration_minutes, COALESCE(a.final_price, s.price) AS price
            FROM appointments a
            JOIN barbers b ON b.id = a.barber_id
            JOIN services s ON s.id = a.service_id
            WHERE a.status = 'CONFIRMED'
              AND a.reminder_sent_at IS NULL
              AND a.appointment_time > ? AND a.appointment_time <= ?
            ORDER BY a.appointment_time
            """;
        List<DueReminder> due = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, DbUtil.fmt(now));
            stmt.setString(2, DbUtil.fmt(now.plusMinutes(leadMinutes)));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    String customer = rs.getString("customer_name");
                    Optional<String> email = customerDAO.findEmail(conn, customer);
                    if (email.isEmpty()) {
                        continue;
                    }
                    String stored = rs.getString("appointment_time");
                    due.add(new DueReminder(
                            rs.getInt("id"), stored, customer, email.get(),
                            rs.getString("barber_name"), rs.getString("title"),
                            rs.getInt("duration_minutes"), LocalDateTime.parse(stored), rs.getDouble("price")));
                }
            }
        }
        return due;
    }

    /**
     * Marks the reminder as sent so no one else sends it too. Returns true only for the single caller
     * that wins. Fails if the appointment was cancelled or moved since it was read, so a reminder is
     * never sent for a time the customer no longer has.
     */
    public boolean claim(DueReminder reminder, LocalDateTime now) throws SQLException {
        String sql = """
            UPDATE appointments SET reminder_sent_at = ?
            WHERE id = ? AND reminder_sent_at IS NULL AND status = 'CONFIRMED' AND appointment_time = ?
            """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, now.toString());
            stmt.setInt(2, reminder.appointmentId());
            stmt.setString(3, reminder.storedStart());
            return stmt.executeUpdate() > 0;
        }
    }

    /** Undoes a claim after the email failed to send, so it is tried again. */
    public void release(int appointmentId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE appointments SET reminder_sent_at = NULL WHERE id = ?")) {
            stmt.setInt(1, appointmentId);
            stmt.executeUpdate();
        }
    }
}
