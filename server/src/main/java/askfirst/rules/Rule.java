package askfirst.rules;

/** What holds for one region, one kind of profile and one purpose. One row of rules.csv. */
public record Rule(Mode mode, boolean browserSignalIsANo, String source) {

    public enum Mode {
        /** Off until the person says yes. */
        ASK_FIRST,
        /** On until the person says no. */
        ON_UNTIL_NO,
        /** Always off, and never asked. */
        NEVER
    }
}
