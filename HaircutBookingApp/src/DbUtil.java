package dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** Helpers shared by the DAOs. */
final class DbUtil {
    private DbUtil() {
    }

    /** Date-times are stored as ISO text truncated to the minute, so text comparison matches time order. */
    static String fmt(LocalDateTime time) {
        return time.truncatedTo(ChronoUnit.MINUTES).toString();
    }

    /**
     * Starts a write transaction that takes the database's write lock immediately.
     * A second booking running at the same moment waits here until the first has finished,
     * so "check the slot is free, then insert" can never interleave between two customers.
     */
    static void begin(Connection conn) throws SQLException {
        exec(conn, "BEGIN IMMEDIATE");
    }

    static void commit(Connection conn) throws SQLException {
        exec(conn, "COMMIT");
    }

    static void rollback(Connection conn) {
        try {
            exec(conn, "ROLLBACK");
        } catch (SQLException ignored) {
            // no transaction was open (e.g. BEGIN itself failed)
        }
    }

    private static void exec(Connection conn, String sql) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        }
    }
}
