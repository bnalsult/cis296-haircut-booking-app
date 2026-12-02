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
}