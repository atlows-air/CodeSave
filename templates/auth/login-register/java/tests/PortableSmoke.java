package codesave.auth;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

public final class PortableSmoke {
    static final String PASSWORD = "example-only 密码 phrase 😀";

    public static void main(String[] args) {
        MutableClock clock = new MutableClock();
        AuthService.PasswordHasher hasher = new Pbkdf2PasswordHasher();
        InMemoryAuthStore store = new InMemoryAuthStore(clock);
        AuthService auth = new AuthService(store, hasher, clock);
        rejected(400, () -> auth.register("ab", PASSWORD));
        rejected(400, () -> auth.register("short_pass", "too short"));
        rejected(400, () -> auth.register("bad_unicode", "example-only-password" + ((char) 0xd800)));
        rejected(401, () -> auth.login("not_found", PASSWORD));
        check(auth.register("  Demo_User  ", PASSWORD).equals("demo_user"), "normalized name");
        rejected(409, () -> auth.register("DEMO_USER", PASSWORD));
        rejected(401, () -> auth.login("demo_user", "wrong"));
        check(!auth.getCurrentUser("not a token").isPresent(), "registration creates no session");
        AuthService.Session first = auth.login("DEMO_USER", PASSWORD);
        check(first.maxAgeSeconds() == 28800 && first.token().length() == 43, "token and duration");
        check(!first.toString().contains(first.token()), "do not leak token in toString");
        check(auth.getCurrentUser(first.token()).orElse("").equals("demo_user"), "session resolves");
        AuthService.Session rotated = auth.login("demo_user", PASSWORD, first.token());
        check(!auth.getCurrentUser(first.token()).isPresent(), "old token revoked");
        check(auth.getCurrentUser(rotated.token()).isPresent(), "rotated session works");
        auth.logout(rotated.token());
        auth.logout(rotated.token());
        check(!auth.getCurrentUser(rotated.token()).isPresent(), "logout revokes immediately");
        AuthService.Session expires = auth.login("demo_user", PASSWORD);
        clock.now = clock.now.plusSeconds(28799);
        check(auth.getCurrentUser(expires.token()).isPresent(), "session before expiry");
        clock.now = clock.now.plusSeconds(1);
        check(!auth.getCurrentUser(expires.token()).isPresent(), "session precisely expires");
        AuthService empty = new AuthService(new InMemoryAuthStore(clock), hasher, clock);
        rejected(401, () -> empty.login("demo_user", PASSWORD));
        System.out.println("passed: portable auth flow, Unicode credentials, storage reset and expiry");
    }

    static void rejected(int status, Runnable operation) {
        try { operation.run(); }
        catch (AuthException error) {
            check(error.status() == status, "wrong rejection status: " + error.status());
            return;
        }
        throw new AssertionError("accepted invalid operation");
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-02T00:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { throw new UnsupportedOperationException(); }
        @Override public Instant instant() { return now; }
    }
}
