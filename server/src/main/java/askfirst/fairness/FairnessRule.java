package askfirst.fairness;

/**
 * What the check refuses, and where each rule comes from. "CCPA regulations" are title 11, division 6 of
 * the California Code of Regulations.
 */
public enum FairnessRule {
    ANSWER_PICKED_IN_ADVANCE("GDPR recital 32, EDPB cookie banner report point 10"),
    NO_IS_MISSING("CCPA regulations 7004(a)(2)(C), EDPB cookie banner report point 8"),
    NO_TAKES_MORE_PRESSES("CCPA regulations 7004(a)(2)(A) and (C)"),
    NO_LOOKS_WEAKER("CCPA regulations 7004(a)(2)(D)"),
    NO_IS_NOT_A_NO("CCPA regulations 7004(a)(2)(B)");

    private final String source;

    FairnessRule(String source) {
        this.source = source;
    }

    public String source() {
        return source;
    }
}
