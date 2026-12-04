package dao;

import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import model.Reward;
import model.RewardPolicy;
import model.RewardType;

public class RewardDAO {

    // ---------- Public API (opens its own connection) ----------

    public int getPoints(String customerName) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return getPoints(conn, customerName);
        }
    }

    public int getLifetimeVisits(String customerName) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return getLifetimeVisits(conn, customerName);
        }
    }

    /** All active rewards in the catalog, cheapest first. */
    public List<Reward> findActive() throws SQLException {
        List<Reward> rewards = new ArrayList<>();
        String sql = REWARD_SELECT + " WHERE active = 1 ORDER BY points_cost, id";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                rewards.add(map(rs));
            }
        }
        return rewards;
    }

    /** The rewards this customer could redeem right now on the given service. */
    public List<Reward> findAvailableFor(String customerName, int serviceId) throws SQLException {
        int points = getPoints(customerName);
        int visits = getLifetimeVisits(customerName);
        List<Reward> available = new ArrayList<>();
        for (Reward reward : findActive()) {
            if (RewardPolicy.checkRedeemable(reward, points, visits, serviceId).isEmpty()) {
                available.add(reward);
            }
        }
        return available;
    }

    /** Points the customer still needs before they can afford the reward (0 if they can). */
    public int pointsNeeded(String customerName, Reward reward) throws SQLException {
        return Math.max(0, reward.getPointsCost() - getPoints(customerName));
    }

    // ---------- Package-private: run inside AppointmentDAO's transactions ----------

    int getPoints(Connection conn, String customerName) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("SELECT points FROM rewards WHERE customer_name = ?")) {
            stmt.setString(1, customerName);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt("points") : 0;
            }
        }
    }

    int getLifetimeVisits(Connection conn, String customerName) throws SQLException {
        String sql = "SELECT COUNT(*) FROM appointments WHERE customer_name = ? AND status = 'COMPLETED'";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, customerName);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    Reward findById(Connection conn, int rewardId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(REWARD_SELECT + " WHERE id = ?")) {
            stmt.setInt(1, rewardId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    void addPoints(Connection conn, String customerName, int points) throws SQLException {
        String sql = """
            INSERT INTO rewards (customer_name, points) VALUES (?, ?)
            ON CONFLICT(customer_name) DO UPDATE SET points = points + excluded.points
            """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, customerName);
            stmt.setInt(2, points);
            stmt.executeUpdate();
        }
    }

    /** Deducts points only if the customer has enough. Returns false otherwise. */
    boolean spendPoints(Connection conn, String customerName, int points) throws SQLException {
        String sql = "UPDATE rewards SET points = points - ? WHERE customer_name = ? AND points >= ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, points);
            stmt.setString(2, customerName);
            stmt.setInt(3, points);
            return stmt.executeUpdate() > 0;
        }
    }

    // ---------- Helpers ----------

    private static final String REWARD_SELECT = """
        SELECT id, name, type, value, points_cost, min_lifetime_visits, service_id, active
        FROM reward_catalog
        """;

    private static Reward map(ResultSet rs) throws SQLException {
        int serviceId = rs.getInt("service_id");
        Integer serviceIdOrNull = rs.wasNull() ? null : serviceId;
        return new Reward(
                rs.getInt("id"),
                rs.getString("name"),
                RewardType.valueOf(rs.getString("type")),
                rs.getDouble("value"),
                rs.getInt("points_cost"),
                rs.getInt("min_lifetime_visits"),
                serviceIdOrNull,
                rs.getInt("active") == 1
        );
    }
}
