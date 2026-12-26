package askfirst.fairness;

/** One reason not to send a screen, in words. */
public record Problem(FairnessRule rule, String inWords) {}
