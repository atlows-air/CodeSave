package codesave.auth;

import org.bouncycastle.crypto.generators.SCrypt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Local-demo authentication backed by the host application's MySQL DataSource. */
@Component
public final class AuthStore {
    public static final int SESSION_TTL_SECONDS = 8 * 60 * 60;
    private static final Pattern USERNAME = Pattern.compile("[a-zA-Z0-9_]{3,24}");
    private static final Pattern WHITESPACE = Pattern.compile("(?U)^[\\s\\x1c-\\x1f]+|[\\s\\x1c-\\x1f]+$");
    private static final Pattern TOKEN = Pattern.compile("[a-zA-Z0-9_-]{43}");
    private static final SecureRandom RANDOM = new SecureRandom();
    private final DataSource dataSource;
    private final Clock clock;

    @Autowired
    public AuthStore(DataSource dataSource) {
        this(dataSource, Clock.systemUTC());
    }

    AuthStore(DataSource dataSource, Clock clock) {
        this.dataSource = dataSource;
        this.clock = clock;
    }

    public String register(String username, String password) throws SQLException {
        String name = credentials(username, password, true);
        byte[] salt = random(16);
        byte[] digest = passwordHash(password, salt);
        try (var conn = connect(); var sql = conn.prepareStatement("""
                INSERT INTO codesave_auth_user (username, salt, password_hash) VALUES (?, ?, ?)
                """)) {
            sql.setString(1, name);
            sql.setBytes(2, salt);
            sql.setBytes(3, digest);
            sql.executeUpdate();
        } catch (SQLException error) {
            if (error.getErrorCode() == 1062 && "23000".equals(error.getSQLState())) {
                throw new AuthException(409, "这个用户名已被使用。");
            }
            throw error;
        }
        return name;
    }

    public Session login(String username, String password) throws SQLException {
        return login(username, password, null);
    }

    /** Replace an existing session if its token came from the same requesting client. */
    public Session login(String username, String password, String previousToken) throws SQLException {
        String name = credentials(username, password, false);
        User user = findUser(name);
        byte[] digest = passwordHash(password, user == null ? new byte[16] : user.salt());
        boolean matches = MessageDigest.isEqual(digest, user == null ? new byte[32] : user.digest());
        if (user == null || !matches) throw new AuthException(401, "用户名或密码不正确。");
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(random(32));
        long now = clock.instant().getEpochSecond();
        try (var conn = connect()) {
            conn.setAutoCommit(false);
            try {
                if (validToken(previousToken)) revoke(conn, previousToken);
                try (var sql = conn.prepareStatement("INSERT INTO codesave_auth_session (token_hash, user_id, expires_at) VALUES (?, ?, ?)")) {
                    sql.setBytes(1, tokenHash(token));
                    sql.setLong(2, user.id());
                    sql.setLong(3, now + SESSION_TTL_SECONDS);
                    sql.executeUpdate();
                }
                conn.commit();
            } catch (SQLException error) {
                try { conn.rollback(); } catch (SQLException rollback) { error.addSuppressed(rollback); }
                throw error;
            }
        }
        return new Session(name, token, SESSION_TTL_SECONDS);
    }

    public Optional<String> getCurrentUser(String token) throws SQLException {
        if (!validToken(token)) return Optional.empty();
        try (var conn = connect(); var sql = conn.prepareStatement("""
                SELECT u.username FROM codesave_auth_session s JOIN codesave_auth_user u ON s.user_id = u.id
                WHERE s.token_hash = ? AND s.expires_at > ?
                """)) {
            sql.setBytes(1, tokenHash(token));
            sql.setLong(2, clock.instant().getEpochSecond());
            try (var rows = sql.executeQuery()) {
                return rows.next() ? Optional.of(rows.getString(1)) : Optional.empty();
            }
        }
    }

    public void logout(String token) throws SQLException {
        if (validToken(token)) try (var conn = connect()) { revoke(conn, token); }
    }

    static boolean validToken(String token) {
        return token != null && TOKEN.matcher(token).matches();
    }

    private Connection connect() throws SQLException {
        Connection conn = dataSource.getConnection();
        try {
            // This store manages its own connections and does not join a caller's transaction.
            if (!conn.getAutoCommit()) conn.setAutoCommit(true);
            return conn;
        } catch (SQLException error) {
            try { conn.close(); } catch (SQLException close) { error.addSuppressed(close); }
            throw error;
        }
    }

    private User findUser(String name) throws SQLException {
        try (var conn = connect(); var sql = conn.prepareStatement("SELECT id, salt, password_hash FROM codesave_auth_user WHERE username = ?")) {
            sql.setString(1, name);
            try (var rows = sql.executeQuery()) {
                return rows.next() ? new User(rows.getLong(1), rows.getBytes(2), rows.getBytes(3)) : null;
            }
        }
    }

    private static void revoke(Connection conn, String token) throws SQLException {
        try (var sql = conn.prepareStatement("DELETE FROM codesave_auth_session WHERE token_hash = ?")) {
            sql.setBytes(1, tokenHash(token));
            sql.executeUpdate();
        }
    }

    private static String credentials(String username, String password, boolean signup) {
        String name = username == null ? "" : WHITESPACE.matcher(username).replaceAll("");
        if (!USERNAME.matcher(name).matches()) {
            throw new AuthException(400, "用户名需为 3–24 位字母、数字或下划线。");
        }
        int minimum = signup ? 15 : 1;
        int length = password == null ? 0 : password.codePointCount(0, password.length());
        if (length < minimum || length > 128) {
            throw new AuthException(400, "密码长度须为 " + minimum + "–128 个字符。");
        }
        if (!StandardCharsets.UTF_8.newEncoder().canEncode(password)) {
            throw new AuthException(400, "密码包含无效字符。");
        }
        return name.toLowerCase(Locale.ROOT);
    }

    private static byte[] passwordHash(String password, byte[] salt) {
        return SCrypt.generate(password.getBytes(StandardCharsets.UTF_8), salt, 1 << 15, 8, 3, 32);
    }

    private static byte[] tokenHash(String token) {
        try { return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private static byte[] random(int count) {
        byte[] bytes = new byte[count];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    private record User(long id, byte[] salt, byte[] digest) {}

    public record Session(String username, String token, int maxAgeSeconds) {
        @Override public String toString() { return "Session[username=" + username + ", maxAgeSeconds=" + maxAgeSeconds + "]"; }
    }
}
