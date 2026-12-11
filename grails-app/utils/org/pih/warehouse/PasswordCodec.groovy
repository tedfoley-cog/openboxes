package org.pih.warehouse

import org.apache.commons.codec.binary.Base64

import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Hashes passwords with salted PBKDF2-HMAC-SHA256, stored as
 * "pbkdf2_sha256$<iterations>$<base64 salt>$<base64 hash>".
 *
 * Hashes created before salting was introduced are unsalted Base64(SHA-1)
 * values; {@link #matches} still verifies them so existing logins keep working.
 */
class PasswordCodec {

    static final String ALGORITHM_PREFIX = 'pbkdf2_sha256'
    static final int ITERATIONS = 310000
    static final int SALT_BYTES = 16
    static final int KEY_LENGTH_BITS = 256
    static final SecureRandom RANDOM = new SecureRandom()

    static encode = { String str ->
        byte[] salt = new byte[SALT_BYTES]
        RANDOM.nextBytes(salt)
        return [ALGORITHM_PREFIX, ITERATIONS, Base64.encodeBase64String(salt), Base64.encodeBase64String(pbkdf2(str, salt, ITERATIONS))].join('$')
    }

    /**
     * Verifies a raw password against a stored hash. The raw password is always
     * hashed before comparison, so a stored hash is never accepted as a password.
     */
    static boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || !storedHash) {
            return false
        }
        if (isLegacyHash(storedHash)) {
            return MessageDigest.isEqual(legacyDigest(rawPassword).getBytes('UTF-8'), storedHash.getBytes('UTF-8'))
        }
        String[] parts = storedHash.split('\\$')
        if (parts.length != 4 || !parts[1].isInteger()) {
            return false
        }
        byte[] expected = Base64.decodeBase64(parts[3])
        return MessageDigest.isEqual(expected, pbkdf2(rawPassword, Base64.decodeBase64(parts[2]), parts[1] as int))
    }

    static boolean isLegacyHash(String storedHash) {
        return storedHash != null && !storedHash.startsWith(ALGORITHM_PREFIX + '$')
    }

    static byte[] pbkdf2(String password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        try {
            return SecretKeyFactory.getInstance('PBKDF2WithHmacSHA256').generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    static String legacyDigest(String password) {
        MessageDigest md = MessageDigest.getInstance('SHA')
        md.update(password.getBytes('UTF-8'))
        return new String(Base64.encodeBase64(md.digest()))
    }
}
