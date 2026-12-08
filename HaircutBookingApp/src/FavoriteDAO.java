package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/* Gen-AI Usage:

    AI was used to create this class using the design requirements and existing code.
    
*/

public class FavoriteDAO {

    /** Marks a barber as a favorite. Safe to call twice. */
    public void add(String customerName, int barberId) throws SQLException {
        String sql = "INSERT OR IGNORE INTO favorites (customer_name, barber_id) VALUES (?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, customerName);
            stmt.setInt(2, barberId);
            stmt.executeUpdate();
        }
    }

    public void remove(String customerName, int barberId) throws SQLException {
        String sql = "DELETE FROM favorites WHERE customer_name = ? AND barber_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, customerName);
            stmt.setInt(2, barberId);
            stmt.executeUpdate();
        }
    }
}
