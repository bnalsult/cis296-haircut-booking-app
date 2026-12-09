package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import model.Service;

public class ServiceDAO {

    public List<Service> findAll() throws SQLException {
        List<Service> services = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id, title, price FROM services ORDER BY id")) {
            while (rs.next()) {
                services.add(new Service(rs.getInt("id"), rs.getString("title"), rs.getDouble("price")));
            }
        }
        return services;
    }
}
