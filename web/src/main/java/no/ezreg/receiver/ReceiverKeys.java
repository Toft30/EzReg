package no.ezreg.receiver;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Lagar og hashar API-nøklar for mottakarar. */
public final class ReceiverKeys {

    private static final SecureRandom RANDOM = new SecureRandom();

    private ReceiverKeys() {
    }

    /** Ein tilfeldig nøkkel, t.d. "ezr_Qm9...". 192 bit, så han treng ikkje vere hasha med bcrypt. */
    public static String generate() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return "ezr_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String hash(String key) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
