package com.bouncerz.ui;

import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * The launcher password is never kept as typed: preferences hold a random salt and a SHA-256
 * digest of the password. This guards what shows on the home screen; it is not encryption of
 * the apps themselves, which keep their own data.
 */
public final class Lock {

    private static final int SALT_BYTES = 16;

    private Lock() {
    }

    /** A fresh random salt, hex encoded. */
    public static String newSalt() {
        byte[] bytes = new byte[SALT_BYTES];
        try {
            new SecureRandom().nextBytes(bytes);
        } catch (Throwable t) {
            // Even without a secure source the salt only has to be unique, not secret.
            long seed = System.nanoTime() ^ (System.currentTimeMillis() << 21);
            for (int i = 0; i < bytes.length; i++) {
                bytes[i] = (byte) (seed >>> ((i % 8) * 8));
            }
        }
        return toHex(bytes);
    }

    public static String hash(String salt, String password) {
        if (salt == null || password == null) {
            return "";
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt.getBytes("UTF-8"));
            digest.update((byte) 0);
            digest.update(password.getBytes("UTF-8"));
            return toHex(digest.digest());
        } catch (Throwable t) {
            return "";
        }
    }

    /** True when {@code typed} is the password behind this salt and digest. */
    public static boolean matches(String salt, String digest, String typed) {
        if (digest == null || digest.length() == 0 || typed == null) {
            return false;
        }
        String candidate = hash(salt, typed);
        return candidate.length() == digest.length() && candidate.equals(digest);
    }

    private static String toHex(byte[] bytes) {
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            out.append(Character.forDigit((b >> 4) & 0xF, 16));
            out.append(Character.forDigit(b & 0xF, 16));
        }
        return out.toString();
    }
}
