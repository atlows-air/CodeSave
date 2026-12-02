package codesave.auth;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/** The existing CodeSave MySQL schema and transactions, behind the Java core's storage interface. */
public final class MysqlAuthStore implements AuthStore {
    private final DataSource dataSource;

    public MysqlAuthStore(DataSource dataSource) { this.dataSource = dataSource; }

    @Override public boolean createUser(String username, byte[] salt, byte[] digest) {
        try (Connection conn = connect(); PreparedStatement sql = conn.prepareStatement(
                "INSERT INTO codesave_auth_user (username, salt, password_hash) VALUES (?, ?, ?)")) {
            sql.setString(1, username);
            sql.setBytes(2, salt);
            sql.setBytes(3, digest);
            return sql.executeUpdate() == 1;
        } catch (SQLException error) {
            if (error.getErrorCode() == 1062 && "23000".equals(error.getSQLState())) return false;
            throw unavailable(error);
        }
    }

    @Override public Optional<PasswordRecord> findPassword(String username) {
        try (Connection conn = connect(); PreparedStatement sql = conn.prepareStatement(
                "SELECT id, salt, password_hash FROM codesave_auth_user WHERE username = ?")) {
            sql.setString(1, username);
            try (ResultSet rows = sql.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                return Optional.of(new PasswordRecord(Long.toString(rows.getLong(1)), rows.getBytes(2), rows.getBytes(3)));
            }
        } catch (SQLException error) { throw unavailable(error); }
    }

    @Override public void replaceSession(String accountId, byte[] previousTokenHash, byte[] tokenHash, long expiresAt) {
        try (Connection conn = connect()) {
            conn.setAutoCommit(false);
            try {
                if (previousTokenHash != null) revoke(conn, previousTokenHash);
                try (PreparedStatement sql = conn.prepareStatement(
                        "INSERT INTO codesave_auth_session (token_hash, user_id, expires_at) VALUES (?, ?, ?)")) {
                    sql.setBytes(1, tokenHash);
                    sql.setLong(2, Long.parseLong(accountId));
                    sql.setLong(3, expiresAt);
                    sql.executeUpdate();
                }
                conn.commit();
            } catch (SQLException | RuntimeException error) {
                try { conn.rollback(); } catch (SQLException rollback) { error.addSuppressed(rollback); }
                throw error;
            }
        } catch (SQLException error) { throw unavailable(error); }
    }

    @Override public Optional<String> findSessionUser(byte[] tokenHash, long now) {
        try (Connection conn = connect(); PreparedStatement sql = conn.prepareStatement(
                "SELECT u.username FROM codesave_auth_session s JOIN codesave_auth_user u ON s.user_id = u.id "
                + "WHERE s.token_hash = ? AND s.expires_at > ?")) {
            sql.setBytes(1, tokenHash);
            sql.setLong(2, now);
            try (ResultSet rows = sql.executeQuery()) {
                return rows.next() ? Optional.of(rows.getString(1)) : Optional.empty();
            }
        } catch (SQLException error) { throw unavailable(error); }
    }

    @Override public void removeSession(byte[] tokenHash) {
        try (Connection conn = connect()) { revoke(conn, tokenHash); }
        catch (SQLException error) { throw unavailable(error); }
    }

    private Connection connect() throws SQLException {
        Connection conn = dataSource.getConnection();
        try {
            if (!conn.getAutoCommit()) conn.setAutoCommit(true);
            return conn;
        } catch (SQLException error) {
            try { conn.close(); } catch (SQLException close) { error.addSuppressed(close); }
            throw error;
        }
    }

    private static void revoke(Connection conn, byte[] tokenHash) throws SQLException {
        try (PreparedStatement sql = conn.prepareStatement("DELETE FROM codesave_auth_session WHERE token_hash = ?")) {
            sql.setBytes(1, tokenHash);
            sql.executeUpdate();
        }
    }

    private static AccessException unavailable(SQLException error) {
        return new AccessException("MySQL authentication storage unavailable.", error);
    }
}
