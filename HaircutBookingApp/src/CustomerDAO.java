package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import model.CustomerName;
import model.Emails;

/**
 * Customer contact details. Every customer the app knows about has a row here; the email stays empty
 * until it is collected. Customers are matched by name ignoring case and surrounding spaces.
 */
public class CustomerDAO {

    public Optional<String> findEmail(String customerName) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return findEmail(conn, customerName);
        }
    }

    public boolean hasEmail(String customerName) throws SQLException {
        return findEmail(customerName).isPresent();
    }

    /**
     * Saves (or replaces) the customer's email, creating their customer row if needed.
     * Returns false and saves nothing if the address isn't valid.
     */
    public boolean setEmail(String customerName, String email) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return setEmail(conn, customerName, email);
        }
    }

    /** Names of customers who still need to be asked for an email, alphabetical. */
    public List<String> findCustomersWithoutEmail() throws SQLException {
        List<String> names = new ArrayList<>();
        String sql = "SELECT name FROM customers WHERE email IS NULL OR TRIM(email) = '' ORDER BY name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                names.add(rs.getString("name"));
            }
        }
        return names;
    }

    // ---------- Package-private: used inside booking transactions ----------

    Optional<String> findEmail(Connection conn, String customerName) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("SELECT email FROM customers WHERE name_key = ?")) {
            stmt.setString(1, CustomerName.key(customerName));
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    String email = rs.getString("email");
                    if (email != null && !email.isBlank()) {
                        return Optional.of(email);
                    }
                }
                return Optional.empty();
            }
        }
    }

    /** Makes sure the customer has a row (with no email yet if they are new). */
    void ensureExists(Connection conn, String customerName) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "INSERT OR IGNORE INTO customers (name_key, name, email) VALUES (?, ?, NULL)")) {
            stmt.setString(1, CustomerName.key(customerName));
            stmt.setString(2, customerName.trim());
            stmt.executeUpdate();
        }
    }

    boolean setEmail(Connection conn, String customerName, String email) throws SQLException {
        if (!Emails.isValid(email)) {
            return false;
        }
        String sql = """
            INSERT INTO customers (name_key, name, email) VALUES (?, ?, ?)
            ON CONFLICT(name_key) DO UPDATE SET email = excluded.email
            """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, CustomerName.key(customerName));
            stmt.setString(2, customerName.trim());
            stmt.setString(3, email.trim());
            stmt.executeUpdate();
        }
        return true;
    }
}
