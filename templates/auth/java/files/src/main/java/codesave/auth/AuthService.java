package codesave.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/** Java 8 authentication logic; the host supplies storage and its password hashing policy. */
public final class AuthService {
    public static final int SESSION_TTL_SECONDS = 8 * 60 * 60;
    private static final int SALT_BYTES = 16;
    private static final int DIGEST_BYTES = 32;
    private static final Pattern USERNAME = Pattern.compile("[a-zA-Z0-9_]{3,24}");
    private static final Pattern WHITESPACE = Pattern.compile("(?U)^[\\s\\x1c-\\x1f]+|[\\s\\x1c-\\x1f]+$");
    private static final Pattern TOKEN = Pattern.compile("[a-zA-Z0-9_-]{43}");
    private static final SecureRandom RANDOM = new SecureRandom();
    private final AuthStore store;
    private final PasswordHasher hasher;
    private final Clock clock;

    public AuthService(AuthStore store, PasswordHasher hasher) {
        this(store, hasher, Clock.systemUTC());
    }

    public AuthService(AuthStore store, PasswordHasher hasher, Clock clock) {
        this.store = Objects.requireNonNull(store, "store");
        this.hasher = Objects.requireNonNull(hasher, "hasher");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public String register(String username, String password) {
        String name = credentials(username, password, true);
        byte[] salt = random(SALT_BYTES);
        if (!store.createUser(name, salt, derive(password, salt))) {
            throw new AuthException(409, "这个用户名已被使用。");
        }
        return name;
    }

    public Session login(String username, String password) {
        return login(username, password, null);
    }

    public Session login(String username, String password, String previousToken) {
        String name = credentials(username, password, false);
        AuthStore.PasswordRecord user = store.findPassword(name).orElse(null);
        byte[] digest = derive(password, user == null ? new byte[SALT_BYTES] : user.salt());
        boolean matches = MessageDigest.isEqual(digest, user == null ? new byte[DIGEST_BYTES] : user.digest());
        if (user == null || !matches) throw new AuthException(401, "用户名或密码不正确。");
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(random(32));
        long now = clock.instant().getEpochSecond();
        store.replaceSession(user.accountId(), validToken(previousToken) ? tokenHash(previousToken) : null,
                tokenHash(token), now + SESSION_TTL_SECONDS);
        return new Session(name, token, SESSION_TTL_SECONDS);
    }

    public Optional<String> getCurrentUser(String token) {
        if (!validToken(token)) return Optional.empty();
        return store.findSessionUser(tokenHash(token), clock.instant().getEpochSecond());
    }

    public void logout(String token) {
        if (validToken(token)) store.removeSession(tokenHash(token));
    }

    private byte[] derive(String password, byte[] salt) {
        byte[] digest = hasher.derive(password, salt);
        if (digest == null || digest.length != DIGEST_BYTES) {
            throw new IllegalStateException("PasswordHasher must return a 32-byte digest.");
        }
        return digest;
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

    private static boolean validToken(String token) {
        return token != null && TOKEN.matcher(token).matches();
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

    @FunctionalInterface
    public interface PasswordHasher {
        /** Return a 32-byte digest; new registrations supply a random 16-byte salt. */
        byte[] derive(String password, byte[] salt);
    }

    public static final class Session {
        private final String username;
        private final String token;
        private final int maxAgeSeconds;

        private Session(String username, String token, int maxAgeSeconds) {
            this.username = username;
            this.token = token;
            this.maxAgeSeconds = maxAgeSeconds;
        }

        public String username() { return username; }
        public String token() { return token; }
        public int maxAgeSeconds() { return maxAgeSeconds; }

        @Override public String toString() { return "Session[username=" + username + ", maxAgeSeconds=" + maxAgeSeconds + "]"; }
    }
}
