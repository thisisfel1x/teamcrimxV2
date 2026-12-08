package de.fel1x.teamcrimx.cloud.panel;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

/**
 * Time-based one-time passwords (RFC 6238: HMAC-SHA1, 30 seconds, 6 digits), as shown by every
 * authenticator app. A code is accepted one step early or late (clock drift), but only once.
 */
public final class Totp {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final long STEP_SECONDS = 30L;

    private Totp() {
    }

    /** @return a new secret, Base32 (160 bits) */
    public static String newSecret() {
        byte[] bytes = new byte[20];
        new SecureRandom().nextBytes(bytes);
        StringBuilder builder = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte value : bytes) {
            buffer = (buffer << 8) | (value & 0xFF);
            bits += 8;
            while (bits >= 5) {
                builder.append(ALPHABET.charAt((buffer >> (bits - 5)) & 31));
                bits -= 5;
            }
        }
        if (bits > 0) {
            builder.append(ALPHABET.charAt((buffer << (5 - bits)) & 31));
        }
        return builder.toString();
    }

    /** @return {@code otpauth://} link for the authenticator app (QR code or manual entry) */
    public static String uri(String account, String secret) {
        String label = URLEncoder.encode("CrimxCloud:" + account, StandardCharsets.UTF_8).replace("+", "%20");
        return "otpauth://totp/" + label + "?secret=" + secret + "&issuer=CrimxCloud&algorithm=SHA1&digits=6&period=30";
    }

    /**
     * @param lastStep the step of the last accepted code, a code is never accepted twice
     * @return the step of the accepted code, -1 if the code is wrong
     */
    public static long verify(String secret, String code, long lastStep) {
        if (code == null || !code.matches("\\d{6}")) {
            return -1;
        }
        byte[] key = decode(secret);
        long now = System.currentTimeMillis() / 1000L / STEP_SECONDS;
        int expected = Integer.parseInt(code);
        for (long step = now - 1; step <= now + 1; step++) {
            if (step > lastStep && generate(key, step) == expected) {
                return step;
            }
        }
        return -1;
    }

    private static int generate(byte[] key, long step) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] message = new byte[8];
            for (int i = 7; i >= 0; i--) {
                message[i] = (byte) (step & 0xFF);
                step >>= 8;
            }
            byte[] hash = mac.doFinal(message);
            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24) | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8) | (hash[offset + 3] & 0xFF);
            return binary % 1_000_000;
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HmacSHA1 is part of every JDK", exception);
        }
    }

    private static byte[] decode(String secret) {
        String clean = secret.replace("=", "").replace(" ", "").toUpperCase(java.util.Locale.ROOT);
        byte[] result = new byte[clean.length() * 5 / 8];
        int buffer = 0;
        int bits = 0;
        int index = 0;
        for (char character : clean.toCharArray()) {
            int value = ALPHABET.indexOf(character);
            if (value < 0) {
                throw new IllegalArgumentException("Invalid Base32 secret");
            }
            buffer = (buffer << 5) | value;
            bits += 5;
            if (bits >= 8) {
                result[index++] = (byte) (buffer >> (bits - 8));
                bits -= 8;
            }
        }
        return result;
    }
}
