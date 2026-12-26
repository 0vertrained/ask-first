package askfirst.rules;

import askfirst.record.StoredAnswer;
import askfirst.types.Answer;
import askfirst.types.Source;
import askfirst.types.Why;

/**
 * Whether something is on, whether to ask about it, and why. It only looks at what it is given,
 * so every case can be tested without a server or a database.
 */
public record Decision(boolean on, boolean ask, Why why) {

    /**
     * @param newest the person's newest answer for this purpose, or null if there is none
     * @param wordsHaveChanged whether the question says something else today than when they answered
     */
    public static Decision about(Rule rule, StoredAnswer newest, boolean wordsHaveChanged) {
        return switch (rule.mode()) {
            case NEVER -> new Decision(false, false, Why.NEVER_FOR_CHILDREN);
            case ASK_FIRST -> askFirst(newest, wordsHaveChanged);
            case ON_UNTIL_NO -> onUntilNo(newest, wordsHaveChanged);
        };
    }

    /** An old yes doesn't answer new words, so it is off and the person is asked again. */
    private static Decision askFirst(StoredAnswer newest, boolean wordsHaveChanged) {
        if (newest == null) {
            return new Decision(false, true, Why.NOT_ANSWERED_YET);
        }
        if (wordsHaveChanged) {
            return new Decision(false, true, Why.WORDS_HAVE_CHANGED);
        }
        return newest.answer() == Answer.YES
                ? new Decision(true, false, Why.SAID_YES)
                : new Decision(false, false, whoSaidNo(newest));
    }

    /**
     * A no stays a no, whatever the words say today. An old yes doesn't answer new words here either. It
     * stays on, but because of the rule and not because of that yes.
     */
    private static Decision onUntilNo(StoredAnswer newest, boolean wordsHaveChanged) {
        if (newest != null && newest.answer() == Answer.NO) {
            return new Decision(false, false, whoSaidNo(newest));
        }
        return new Decision(true, false, newest == null || wordsHaveChanged ? Why.ON_UNTIL_NO : Why.SAID_YES);
    }

    private static Why whoSaidNo(StoredAnswer newest) {
        return newest.cameFrom() == Source.BROWSER_SIGNAL ? Why.BROWSER_SAID_NO : Why.SAID_NO;
    }

    /** The answer that counts today, or null. A screen may mark this one and no other. */
    public Answer answerThatCounts() {
        return switch (why) {
            case SAID_YES -> Answer.YES;
            case SAID_NO, BROWSER_SAID_NO -> Answer.NO;
            default -> null;
        };
    }
}
