package askfirst.rules;

import askfirst.types.RuleMode;

/** What holds for one region, one kind of profile and one purpose. One row of rules.csv. */
public record Rule(RuleMode mode, boolean browserSignalIsANo, String source) {}
