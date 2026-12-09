package database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseConnection {
    private static final String URL = "jdbc:sqlite:hair_salon.db";

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL);
    }

    // Creates the tables (if missing) and adds starter barbers and services.
    public static void initialize() {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS barbers (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    specialty TEXT NOT NULL
                )""");

            stmt.execute("""
                CREATE TABLE IF NOT EXISTS services (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    title TEXT NOT NULL,
                    price REAL NOT NULL
                )""");

            stmt.execute("""
                CREATE TABLE IF NOT EXISTS appointments (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    customer_name TEXT NOT NULL,
                    barber_id INTEGER NOT NULL,
                    service_id INTEGER NOT NULL,
                    appointment_time TEXT NOT NULL,
                    status TEXT NOT NULL DEFAULT 'CONFIRMED',
                    FOREIGN KEY (barber_id) REFERENCES barbers(id),
                    FOREIGN KEY (service_id) REFERENCES services(id)
                )""");

            // Where to send a reminder for an appointment (an email or a phone number).
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS reminders (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    appointment_id INTEGER NOT NULL,
                    contact TEXT NOT NULL,
                    FOREIGN KEY (appointment_id) REFERENCES appointments(id)
                )""");

            // Safety net: the database itself refuses two active bookings for the same barber and time.
            stmt.execute("""
                CREATE UNIQUE INDEX IF NOT EXISTS idx_no_double_booking
                ON appointments (barber_id, appointment_time) WHERE status = 'CONFIRMED'
                """);

            stmt.execute("""
                INSERT OR IGNORE INTO barbers (id, name, specialty) VALUES
                    (1, 'Mike', 'Skin Fades & Beard Work'),
                    (2, 'Elena', 'Scissor Cuts & Styling'),
                    (3, 'Devon', 'Classic Cuts & Lineups')
                """);

            stmt.execute("""
                INSERT OR IGNORE INTO services (id, title, price) VALUES
                    (1, 'Classic Haircut', 25.00),
                    (2, 'Fade & Beard Trim', 35.00),
                    (3, 'Buzz Cut', 18.00)
                """);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to set up the database", e);
        }
    }
}
