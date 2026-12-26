package askfirst.screens;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Splits people into two halves for the test, A and B. The same person always lands in the same half,
 * on every device, and nothing has to be stored for it.
 *
 * <p>The name of the test is part of the calculation, so the next test splits people anew. That needs a
 * good hash. With CRC32, which is simpler, two tests can end up with exactly the same halves.
 */
public final class TestGroup {

    /** Stored with every ticket, so that the next test isn't mixed up with this one. */
    public static final String TODAYS_TEST = "details-on-the-screen";

    private TestGroup() {}

    public static String of(String personId) {
        return of(TODAYS_TEST, personId);
    }

    static String of(String test, String personId) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest((test + "/" + personId).getBytes(StandardCharsets.UTF_8));
            return hash[0] % 2 == 0 ? "A" : "B";
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }
}
