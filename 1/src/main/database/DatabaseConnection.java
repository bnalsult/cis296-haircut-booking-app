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
            stmt.execute("CREATE TABLE IF NOT EXISTS barbers (\n" +
                         "    id INTEGER PRIMARY KEY AUTOINCREMENT,\n" +
                         "    name TEXT NOT NULL,\n" +
                         "    specialty TEXT NOT NULL\n" +
                         ")");

            stmt.execute("CREATE TABLE IF NOT EXISTS services (\n" +
                         "    id INTEGER PRIMARY KEY AUTOINCREMENT,\n" +
                         "    title TEXT NOT NULL,\n" +
                         "    price REAL NOT NULL\n" +
                         ")");

            stmt.execute("CREATE TABLE IF NOT EXISTS appointments (\n" +
                         "    id INTEGER PRIMARY KEY AUTOINCREMENT,\n" +
                         "    customer_name TEXT NOT NULL,\n" +
                         "    barber_id INTEGER NOT NULL,\n" +
                         "    service_id INTEGER NOT NULL,\n" +
                         "    appointment_time TEXT NOT NULL,\n" +
                         "    status TEXT NOT NULL DEFAULT 'CONFIRMED',\n" +
                         "    FOREIGN KEY (barber_id) REFERENCES barbers(id),\n" +
                         "    FOREIGN KEY (service_id) REFERENCES services(id)\n" +
                         ")");

            // Safety net: the database itself refuses two active bookings for the same barber and time.
            stmt.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_no_double_booking\n" +
                         "ON appointments (barber_id, appointment_time) WHERE status = 'CONFIRMED'\n");

            stmt.execute("INSERT OR IGNORE INTO barbers (id, name, specialty) VALUES\n" +
                         "    (1, 'Mike', 'Skin Fades & Beard Work'),\n" +
                         "    (2, 'Elena', 'Scissor Cuts & Styling'),\n" +
                         "    (3, 'Devon', 'Classic Cuts & Lineups')\n");

            stmt.execute("INSERT OR IGNORE INTO services (id, title, price) VALUES\n" +
                         "    (1, 'Classic Haircut', 25.00),\n" +
                         "    (2, 'Fade & Beard Trim', 35.00),\n" +
                         "    (3, 'Buzz Cut', 18.00)\n");
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to set up the database", e);
        }
    }
}
