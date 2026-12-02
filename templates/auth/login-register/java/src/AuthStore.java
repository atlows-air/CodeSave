package codesave.auth;

import java.util.Optional;

/** The host owns persistence; the authentication service never opens a database. */
public interface AuthStore {
    /** Atomically insert a normalized name, returning false only if that name already exists. */
    boolean createUser(String username, byte[] salt, byte[] digest);

    Optional<PasswordRecord> findPassword(String username);

    /** Insert the new token hash and revoke the previous one in one operation, or do neither on failure. */
    void replaceSession(String accountId, byte[] previousTokenHash, byte[] tokenHash, long expiresAt);

    /** Return the account name only if the session exists and expires strictly after now. */
    Optional<String> findSessionUser(byte[] tokenHash, long now);

    void removeSession(byte[] tokenHash);

    final class PasswordRecord {
        private final String accountId;
        private final byte[] salt;
        private final byte[] digest;

        public PasswordRecord(String accountId, byte[] salt, byte[] digest) {
            this.accountId = accountId;
            this.salt = salt.clone();
            this.digest = digest.clone();
        }

        public String accountId() { return accountId; }
        public byte[] salt() { return salt.clone(); }
        public byte[] digest() { return digest.clone(); }
    }

    final class AccessException extends RuntimeException {
        public AccessException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
