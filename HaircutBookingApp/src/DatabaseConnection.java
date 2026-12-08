package database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import model.CustomerName;

public class DatabaseConnection {
    private static final String URL = "jdbc:sqlite:hair_salon.db";

    public static Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(URL);
        // If another connection is writing, wait up to 5 seconds instead of failing immediately.
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA busy_timeout = 5000");
        }
        return conn;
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
                reminder_sent_at TEXT,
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

        String durationTriggerInsert = """
            CREATE TRIGGER IF NOT EXISTS trg_services_duration_insert
            BEFORE INSERT ON services
            WHEN NEW.duration_minutes NOT IN (15, 30, 45, 60)
            BEGIN
                SELECT RAISE(ABORT, 'Service duration must be 15, 30, 45 or 60 minutes');
            END;
            """;

        String durationTriggerUpdate = """
            CREATE TRIGGER IF NOT EXISTS trg_services_duration_update
            BEFORE UPDATE OF duration_minutes ON services
            WHEN NEW.duration_minutes NOT IN (15, 30, 45, 60)
            BEGIN
                SELECT RAISE(ABORT, 'Service duration must be 15, 30, 45 or 60 minutes');
            END;
            """;

        String createCustomers = """
            CREATE TABLE IF NOT EXISTS customers (
                name_key TEXT PRIMARY KEY,   -- name without surrounding spaces, ASCII-lowercased
                name TEXT NOT NULL,
                email TEXT                   -- NULL until the customer gives one
            );
            """;

        String createShifts = """
            CREATE TABLE IF NOT EXISTS barber_shifts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                barber_id INTEGER NOT NULL,
                start_time TEXT NOT NULL,
                end_time TEXT NOT NULL,
                CHECK (end_time > start_time),
                FOREIGN KEY (barber_id) REFERENCES barbers(id)
            );
            """;

        String createShiftIndex = """
            CREATE INDEX IF NOT EXISTS idx_shifts_barber_start ON barber_shifts (barber_id, start_time);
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
                (3, 'Buzz Cut', 30, 18.00);
            """;

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
            boolean firstShiftSetup = !tableExists(conn, "barber_shifts");
            stmt.execute(createUsers);
            stmt.execute(createBarbers);
            stmt.execute(createServices);
            // Databases from earlier versions may hold lengths that aren't 15/30/45/60:
            // round them up (never shorter, so a barber is never double-booked by the change).
            stmt.execute("""
                UPDATE services
                SET duration_minutes = MIN(60, MAX(15, ((duration_minutes + 14) / 15) * 15))
                WHERE duration_minutes NOT IN (15, 30, 45, 60)
                """);
            stmt.execute(durationTriggerInsert);
            stmt.execute(durationTriggerUpdate);
            stmt.execute(createAppointments);
            stmt.execute(createFavorites);
            stmt.execute(createRewards);
            stmt.execute(createRewardCatalog);
            stmt.execute(createCustomers);
            stmt.execute(createShifts);
            stmt.execute(createShiftIndex);
            migrateAppointmentsTable(conn);
            backfillCustomers(conn);
            stmt.execute(seedBarbers);
            stmt.execute(seedServices);
            stmt.execute(seedRewards);
            if (firstShiftSetup) {
                seedDefaultShifts(conn);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to initialize SQLite database", e);
        }
    }

    private static boolean tableExists(Connection conn, String table) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?")) {
            stmt.setString(1, table);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Demo data for a brand-new shifts table: every barber works 9am-5pm on weekdays for the next two weeks. */
    private static void seedDefaultShifts(Connection conn) throws SQLException {
        List<Integer> barberIds = new ArrayList<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id FROM barbers")) {
            while (rs.next()) {
                barberIds.add(rs.getInt("id"));
            }
        }

        String sql = "INSERT INTO barber_shifts (barber_id, start_time, end_time) VALUES (?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            LocalDate today = LocalDate.now();
            for (int barberId : barberIds) {
                for (int d = 0; d < 14; d++) {
                    LocalDate date = today.plusDays(d);
                    if (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
                        continue;
                    }
                    stmt.setInt(1, barberId);
                    stmt.setString(2, date.atTime(9, 0).toString());
                    stmt.setString(3, date.atTime(17, 0).toString());
                    stmt.addBatch();
                }
            }
            stmt.executeBatch();
        }
    }

    /**
     * Gives every customer the app already knows about (from appointments, favorites or rewards) a row in
     * the customers table, with no email yet. Existing rows, and any emails already saved, are untouched.
     */
    private static void backfillCustomers(Connection conn) throws SQLException {
        List<String> names = new ArrayList<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("""
                 SELECT customer_name FROM appointments
                 UNION SELECT customer_name FROM favorites
                 UNION SELECT customer_name FROM rewards
                 """)) {
            while (rs.next()) {
                names.add(rs.getString(1));
            }
        }
        try (PreparedStatement stmt = conn.prepareStatement(
                "INSERT OR IGNORE INTO customers (name_key, name, email) VALUES (?, ?, NULL)")) {
            for (String name : names) {
                stmt.setString(1, CustomerName.key(name));
                stmt.setString(2, name.trim());
                stmt.addBatch();
            }
            stmt.executeBatch();
        }
    }

    /** 
     * Upgrades databases created by earlier versions of the app. Safe to run every startup. 
     * 
     * Gen-AI Usage:
     *     AI was used to create this function to upgrade the appointments table from the previous version.
    */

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
            if (!columns.contains("reminder_sent_at")) {
                stmt.execute("ALTER TABLE appointments ADD COLUMN reminder_sent_at TEXT");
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
