package hotelreservationsystem.security;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Password hashing and verification for locally stored user credentials. */
public final class PasswordHasher {

    private static final String FORMAT = "pbkdf2-sha256";
    private static final String VERSION = "v1";
    private static final int ITERATIONS = 600_000;
    private static final int MIN_ITERATIONS = 100_000;
    private static final int MAX_ITERATIONS = 1_000_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final int KEY_BYTES = KEY_BITS / 8;
    private static final SecureRandom RANDOM = new SecureRandom();
    private PasswordHasher() {
    }

    /** Creates a versioned PBKDF2-HMAC-SHA256 verifier with a fresh random salt. */
    public static String hash(char[] password) {
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("Password must not be empty");
        }

        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] derived = null;
        try {
            derived = derive(password, salt, ITERATIONS);
            return FORMAT + "$" + VERSION + "$" + ITERATIONS + "$"
                    + Base64.getEncoder().withoutPadding().encodeToString(salt) + "$"
                    + Base64.getEncoder().withoutPadding().encodeToString(derived);
        } finally {
            if (derived != null) {
                Arrays.fill(derived, (byte) 0);
            }
            Arrays.fill(salt, (byte) 0);
        }
    }

    /** Returns true only when a supported, well-formed verifier matches. */
    public static boolean verify(char[] password, String encoded) {
        Parsed parsed = parse(encoded);
        if (parsed == null) {
            return false;
        }
        if (password == null || password.length == 0) {
            Arrays.fill(parsed.salt, (byte) 0);
            Arrays.fill(parsed.hash, (byte) 0);
            return false;
        }

        byte[] actual = null;
        try {
            actual = derive(password, parsed.salt, parsed.iterations);
            return MessageDigest.isEqual(parsed.hash, actual);
        } finally {
            if (actual != null) {
                Arrays.fill(actual, (byte) 0);
            }
            Arrays.fill(parsed.salt, (byte) 0);
            Arrays.fill(parsed.hash, (byte) 0);
        }
    }

    /** Constant-time comparison used only while upgrading legacy plain-text records. */
    public static boolean verifyLegacy(char[] password, String stored) {
        if (password == null || password.length == 0 || stored == null || stored.isEmpty()) {
            return false;
        }

        byte[] candidate = utf8(password);
        byte[] legacy = stored.getBytes(StandardCharsets.UTF_8);
        try {
            return MessageDigest.isEqual(candidate, legacy);
        } finally {
            Arrays.fill(candidate, (byte) 0);
            Arrays.fill(legacy, (byte) 0);
        }
    }

    /** Rehashes valid older work factors after successful authentication. */
    public static boolean needsRehash(String encoded) {
        Parsed parsed = parse(encoded);
        if (parsed == null) {
            return false;
        }
        try {
            return parsed.iterations < ITERATIONS;
        } finally {
            Arrays.fill(parsed.salt, (byte) 0);
            Arrays.fill(parsed.hash, (byte) 0);
        }
    }

    private static Parsed parse(String encoded) {
        if (encoded == null) {
            return null;
        }

        String[] parts = encoded.split("\\$", -1);
        if (parts.length != 5 || !FORMAT.equals(parts[0]) || !VERSION.equals(parts[1])) {
            return null;
        }

        try {
            int iterations = Integer.parseInt(parts[2]);
            if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
                return null;
            }

            byte[] salt = Base64.getDecoder().decode(parts[3]);
            byte[] hash = Base64.getDecoder().decode(parts[4]);
            if (salt.length != SALT_BYTES || hash.length != KEY_BYTES) {
                Arrays.fill(salt, (byte) 0);
                Arrays.fill(hash, (byte) 0);
                return null;
            }
            return new Parsed(iterations, salt, hash);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static byte[] derive(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 is unavailable", ex);
        } finally {
            spec.clearPassword();
        }
    }

    private static byte[] utf8(char[] value) {
        ByteBuffer buffer = StandardCharsets.UTF_8.encode(CharBuffer.wrap(value));
        byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        if (buffer.hasArray()) {
            Arrays.fill(buffer.array(), (byte) 0);
        }
        return bytes;
    }

    private static final class Parsed {
        private final int iterations;
        private final byte[] salt;
        private final byte[] hash;

        private Parsed(int iterations, byte[] salt, byte[] hash) {
            this.iterations = iterations;
            this.salt = salt;
            this.hash = hash;
        }
    }
}