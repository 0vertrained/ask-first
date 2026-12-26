package askfirst;

/** Something the server won't do. The code is for the client, the message is for whoever reads the log. */
public class Refusal extends RuntimeException {

    public enum Code {
        NOT_SIGNED_IN,
        /** It doesn't even look like a submission. */
        MALFORMED,
        /** This person can't be asked that, or wasn't. */
        NOT_ALLOWED,
        /** A yes to a question that says something else today. */
        OUTDATED,
        /** The same submission id with a different answer. */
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
