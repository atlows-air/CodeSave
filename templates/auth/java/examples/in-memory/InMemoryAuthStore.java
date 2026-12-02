package codesave.auth;

import java.time.Clock;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Disposable local demo; all accounts and sessions are lost on process exit. */
public final class InMemoryAuthStore implements AuthStore {
    private final Clock clock;
    private final Map<String, PasswordRecord> users = new HashMap<>();
    private final Map<String, String> names = new HashMap<>();
    private final Map<String, Entry> sessions = new HashMap<>();

    public InMemoryAuthStore() { this(Clock.systemUTC()); }

    public InMemoryAuthStore(Clock clock) { this.clock = clock; }

    @Override public synchronized boolean createUser(String username, byte[] salt, byte[] digest) {
        if (users.containsKey(username)) return false;
        String id = UUID.randomUUID().toString();
        users.put(username, new PasswordRecord(id, salt, digest));
        names.put(id, username);
        return true;
    }

    @Override public synchronized Optional<PasswordRecord> findPassword(String username) {
        return Optional.ofNullable(users.get(username));
    }

    @Override public synchronized void replaceSession(String accountId, byte[] previousTokenHash,
                                                       byte[] tokenHash, long expiresAt) {
        String next = key(tokenHash);
        if (sessions.containsKey(next) || !names.containsKey(accountId)) {
            throw new AccessException("Could not create a demo session.", null);
        }
        sessions.values().removeIf(entry -> entry.expiresAt <= clock.instant().getEpochSecond());
        if (previousTokenHash != null) sessions.remove(key(previousTokenHash));
        sessions.put(next, new Entry(accountId, expiresAt));
    }

    @Override public synchronized Optional<String> findSessionUser(byte[] tokenHash, long now) {
        String key = key(tokenHash);
        Entry entry = sessions.get(key);
        if (entry == null) return Optional.empty();
        if (entry.expiresAt <= now) {
            sessions.remove(key);
            return Optional.empty();
        }
        return Optional.ofNullable(names.get(entry.accountId));
    }

    @Override public synchronized void removeSession(byte[] tokenHash) {
        sessions.remove(key(tokenHash));
    }

    private static String key(byte[] value) { return Base64.getEncoder().encodeToString(value); }

    private static final class Entry {
        private final String accountId;
        private final long expiresAt;

        private Entry(String accountId, long expiresAt) {
            this.accountId = accountId;
            this.expiresAt = expiresAt;
        }
    }
}
