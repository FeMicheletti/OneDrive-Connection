package com.shynx.onedriveapi.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class SecureStringUtils {

    private SecureStringUtils() {
    }

    public static boolean constantTimeEquals(String expected, String received) {
        if (expected == null || received == null) return false;

        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), received.getBytes(StandardCharsets.UTF_8));
    }
}