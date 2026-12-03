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

    public static void initialize() {
        String createUsers = """
            CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                username TEXT NOT NULL UNIQUE,
                password TEXT NOT NULL,
                role TEXT NOT NULL DEFAULT 'CUSTOMER'
            );
            """;

        String createBarbers = """
            CREATE TABLE IF NOT EXISTS barbers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                specialty TEXT NOT NULL
            );
            """;

        String createServices = """
            CREATE TABLE IF NOT EXISTS services (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                duration_minutes INTEGER NOT NULL,
                price REAL NOT NULL
            );
            """;

        String createAppointments = """
            CREATE TABLE IF NOT EXISTS appointments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_name TEXT NOT NULL,
                barber_id INTEGER NOT NULL,
                service_id INTEGER NOT NULL,
                appointment_time TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'CONFIRMED',
                FOREIGN KEY (barber_id) REFERENCES barbers(id),
                FOREIGN KEY (service_id) REFERENCES services(id)
            );
            """;

        String seedBarbers = """
            INSERT OR IGNORE INTO barbers (id, name, specialty) VALUES
                (1, 'Mike', 'Skin Fades & Beard Work'),
                (2, 'Elena', 'Scissor Cuts & Styling'),
                (3, 'Devon', 'Classic Cuts & Lineups');
            """;

        String seedServices = """
            INSERT OR IGNORE INTO services (id, title, duration_minutes, price) VALUES
                (1, 'Classic Haircut', 30, 25.00),
                (2, 'Fade & Beard Trim', 45, 35.00),
                (3, 'Buzz Cut', 20, 18.00);
            """;

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
            stmt.execute(createUsers);
            stmt.execute(createBarbers);
            stmt.execute(createServices);
            stmt.execute(createAppointments);
            stmt.execute(seedBarbers);
            stmt.execute(seedServices);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to initialize SQLite database", e);
        }
    }
}