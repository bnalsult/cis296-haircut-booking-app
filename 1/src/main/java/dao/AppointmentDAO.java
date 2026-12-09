package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import model.Appointment;

public class AppointmentDAO {

    // Times (as text like "2026-12-09T10:00") already booked for this barber on this day.
    public List<String> findBookedTimes(int barberId, LocalDate date) throws SQLException {
        List<String> times = new ArrayList<>();
        String sql = "SELECT appointment_time FROM appointments "
                   + "WHERE barber_id = ? AND status = 'CONFIRMED' AND appointment_time LIKE ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, barberId);
            stmt.setString(2, date + "%");
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    times.add(rs.getString("appointment_time"));
                }
            }
        }
        return times;
    }

    // True if this customer already has a confirmed appointment on that date.
    public boolean hasBookingOn(String customerName, LocalDate date) throws SQLException {
        String sql = "SELECT 1 FROM appointments WHERE LOWER(TRIM(customer_name)) = LOWER(TRIM(?)) "
                   + "AND status = 'CONFIRMED' AND appointment_time LIKE ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, customerName);
            stmt.setString(2, date + "%");
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    // Saves a new appointment and returns its id, or -1 if that barber is already booked at that time.
    public int book(String customerName, int barberId, int serviceId, LocalDateTime time) throws SQLException {
        if (findBookedTimes(barberId, time.toLocalDate()).contains(time.toString())) {
            return -1;
        }
        String sql = "INSERT INTO appointments (customer_name, barber_id, service_id, appointment_time) "
                   + "VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, customerName.trim());
            stmt.setInt(2, barberId);
            stmt.setInt(3, serviceId);
            stmt.setString(4, time.toString());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        }
    }

    // A customer's upcoming (not cancelled) appointments, soonest first.
    public List<Appointment> findByCustomer(String customerName) throws SQLException {
        List<Appointment> list = new ArrayList<>();
        String sql = """
            SELECT a.id, a.appointment_time, b.name AS barber, s.title AS service
            FROM appointments a
            JOIN barbers b ON b.id = a.barber_id
            JOIN services s ON s.id = a.service_id
            WHERE LOWER(TRIM(a.customer_name)) = LOWER(TRIM(?)) AND a.status = 'CONFIRMED'
            ORDER BY a.appointment_time
            """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, customerName);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new Appointment(rs.getInt("id"), rs.getString("barber"), rs.getString("service"),
                            LocalDateTime.parse(rs.getString("appointment_time"))));
                }
            }
        }
        return list;
    }

    public void cancel(int appointmentId) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("UPDATE appointments SET status = 'CANCELLED' WHERE id = ?")) {
            stmt.setInt(1, appointmentId);
            stmt.executeUpdate();
        }
    }
}
