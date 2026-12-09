package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import model.Barber;

public class BarberDAO {

    public List<Barber> findAll() throws SQLException {
        List<Barber> barbers = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id, name, specialty FROM barbers ORDER BY name")) {
            while (rs.next()) {
                barbers.add(new Barber(rs.getInt("id"), rs.getString("name"), rs.getString("specialty")));
            }
        }
        return barbers;
    }
}
