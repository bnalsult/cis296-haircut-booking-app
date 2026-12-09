package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class ReminderDAO {

    // Saves the email or phone number to remind for this appointment.
    public void save(int appointmentId, String contact) throws SQLException {
        String sql = "INSERT INTO reminders (appointment_id, contact) VALUES (?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, appointmentId);
            stmt.setString(2, contact);
            stmt.executeUpdate();
        }
    }
}
