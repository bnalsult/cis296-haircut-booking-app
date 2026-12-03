package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import model.Appointment;

public class AppointmentDAO {

    public boolean hasConflict(int barberId, LocalDateTime appointmentTime) throws SQLException {
        String sql = """
            SELECT COUNT(*)
            FROM appointments
            WHERE barber_id = ?
              AND appointment_time = ?
              AND status = 'CONFIRMED'
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, barberId);
            stmt.setString(2, appointmentTime.toString());

            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public boolean save(Appointment appointment) throws SQLException {
        if (hasConflict(appointment.getBarberId(), appointment.getAppointmentTime())) {
            return false;
        }

        String sql = """
            INSERT INTO appointments (customer_name, barber_id, service_id, appointment_time, status)
            VALUES (?, ?, ?, ?, ?)
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, appointment.getCustomerName());
            stmt.setInt(2, appointment.getBarberId());
            stmt.setInt(3, appointment.getServiceId());
            stmt.setString(4, appointment.getAppointmentTime().toString());
            stmt.setString(5, appointment.getStatus());
            return stmt.executeUpdate() > 0;
        }
    }

    public List<Appointment> findAll() throws SQLException {
        List<Appointment> appointments = new ArrayList<>();
        String sql = """
            SELECT id, customer_name, barber_id, service_id, appointment_time, status
            FROM appointments
            ORDER BY appointment_time
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                appointments.add(new Appointment(
                        rs.getInt("id"),
                        rs.getString("customer_name"),
                        rs.getInt("barber_id"),
                        rs.getInt("service_id"),
                        LocalDateTime.parse(rs.getString("appointment_time")),
                        rs.getString("status")
                ));
            }
        }
        return appointments;
    }

    public boolean updateStatus(int appointmentId, String status) throws SQLException {
        String sql = "UPDATE appointments SET status = ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, status);
            stmt.setInt(2, appointmentId);
            return stmt.executeUpdate() > 0;
        }
    }
}