package database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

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
                reward_id INTEGER,
                points_spent INTEGER NOT NULL DEFAULT 0,
                final_price REAL,
                FOREIGN KEY (barber_id) REFERENCES barbers(id),
                FOREIGN KEY (service_id) REFERENCES services(id)
            );
            """;

        String createFavorites = """
            CREATE TABLE IF NOT EXISTS favorites (
                customer_name TEXT NOT NULL,
                barber_id INTEGER NOT NULL,
                PRIMARY KEY (customer_name, barber_id),
                FOREIGN KEY (barber_id) REFERENCES barbers(id)
            );
            """;

        String createRewards = """
            CREATE TABLE IF NOT EXISTS rewards (
                customer_name TEXT PRIMARY KEY,
                points INTEGER NOT NULL DEFAULT 0 CHECK (points >= 0)
            );
            """;

        String createRewardCatalog = """
            CREATE TABLE IF NOT EXISTS reward_catalog (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                type TEXT NOT NULL,                      -- PERCENT_OFF, AMOUNT_OFF or FREE_SERVICE
                value REAL NOT NULL DEFAULT 0,           -- percent or dollars, depending on type
                points_cost INTEGER NOT NULL,
                min_lifetime_visits INTEGER NOT NULL DEFAULT 0,
                service_id INTEGER,                      -- NULL = applies to any service
                active INTEGER NOT NULL DEFAULT 1
            );
            """;

        String seedRewards = """
            INSERT OR IGNORE INTO reward_catalog (id, name, type, value, points_cost, min_lifetime_visits, service_id) VALUES
                (1, '20% Off Any Service', 'PERCENT_OFF', 20, 5, 0, NULL),
                (2, '$10 Off Any Service', 'AMOUNT_OFF', 10, 8, 0, NULL),
                (3, 'Free Classic Haircut (10+ visits)', 'FREE_SERVICE', 0, 10, 10, 1);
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
            stmt.execute(createFavorites);
            stmt.execute(createRewards);
            stmt.execute(createRewardCatalog);
            migrateAppointmentsTable(conn);
            stmt.execute(seedBarbers);
            stmt.execute(seedServices);
            stmt.execute(seedRewards);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to initialize SQLite database", e);
        }
    }

    /** Upgrades databases created by earlier versions of the app. Safe to run every startup. */
    private static void migrateAppointmentsTable(Connection conn) throws SQLException {
        Set<String> columns = new HashSet<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA table_info(appointments)")) {
            while (rs.next()) {
                columns.add(rs.getString("name"));
            }
        }
        try (Statement stmt = conn.createStatement()) {
            if (!columns.contains("reward_id")) {
                stmt.execute("ALTER TABLE appointments ADD COLUMN reward_id INTEGER");
            }
            if (!columns.contains("points_spent")) {
                stmt.execute("ALTER TABLE appointments ADD COLUMN points_spent INTEGER NOT NULL DEFAULT 0");
            }
            if (!columns.contains("final_price")) {
                stmt.execute("ALTER TABLE appointments ADD COLUMN final_price REAL");
            }
            // Bookings made with the earlier fixed "20% off for 5 points" reward.
            if (columns.contains("discount_percent")) {
                stmt.execute("""
                    UPDATE appointments SET reward_id = 1, points_spent = 5
                    WHERE discount_percent > 0 AND points_spent = 0
                    """);
            }
        }
    }
}
