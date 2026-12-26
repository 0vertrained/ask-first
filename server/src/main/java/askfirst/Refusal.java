package askfirst;

/** Something the server won't do. The code is for the client, the message is for whoever reads the log. */
public class Refusal extends RuntimeException {

    public enum Code {
        NOT_SIGNED_IN,
        MALFORMED,
        NOT_ALLOWED,
        UNKNOWN_WORDS,
        SUBMISSION_REUSED,
        UNFAIR_SCREEN
    }

    private final Code code;

    public Refusal(Code code, String message) {
        super(message);
        this.code = code;
    }

    public Code code() {
        return code;
    }
}
