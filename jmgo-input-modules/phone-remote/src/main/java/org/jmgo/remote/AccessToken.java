package org.jmgo.remote;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Random;

/** Shared secret carried in the QR link; without it the server answers 403. */
public final class AccessToken {
    /** No look-alike characters: the link may be typed by hand from the projector screen. */
    static final String ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";
    static final int LENGTH = 10;

    private AccessToken() {}

    public static String generate(Random random) {
        StringBuilder builder = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            builder.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return builder.toString();
    }

    public static boolean matches(String expected, String provided) {
        if (expected == null || expected.isEmpty() || provided == null) return false;
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
    }
}
