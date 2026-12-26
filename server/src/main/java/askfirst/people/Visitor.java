package askfirst.people;

/** Who is asking, and whether their browser sends Global Privacy Control. */
public record Visitor(Person person, boolean browserSaysNo) {}
