package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import model.Barber;

public class BarberDAO {

    public List<Barber> findAll() throws SQLException {
        List<Barber> barbers = new ArrayList<>();
        String sql = "SELECT id, name, specialty FROM barbers ORDER BY name";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                barbers.add(new Barber(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("specialty")
                ));
            }
        }
        return barbers;
    }

    /**
     * Returns all barbers, with the customer's favorites first (alphabetical),
     * followed by everyone else (alphabetical).
     */
    public List<Barber> findAllFavoritesFirst(String customerName) throws SQLException {
        List<Barber> barbers = new ArrayList<>();
        String sql = """
            SELECT b.id, b.name, b.specialty,
                   CASE WHEN f.barber_id IS NULL THEN 0 ELSE 1 END AS is_favorite
            FROM barbers b
            LEFT JOIN favorites f
                   ON f.barber_id = b.id AND f.customer_name = ?
            ORDER BY is_favorite DESC, b.name
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, customerName);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Barber barber = new Barber(
                            rs.getInt("id"),
                            rs.getString("name"),
                            rs.getString("specialty")
                    );
                    barber.setFavorite(rs.getInt("is_favorite") == 1);
                    barbers.add(barber);
                }
            }
        }
        return barbers;
    }
}
