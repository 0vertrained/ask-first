package askfirst;

import askfirst.people.Kind;
import askfirst.people.Person;
import askfirst.record.StoredAnswer;
import askfirst.types.Answer;
import askfirst.types.Purpose;
import askfirst.types.Region;
import askfirst.types.Source;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Made-up people and answers for the tests. */
public final class Given {

    /** These two ids land in group A and in group B. TestGroupTest makes sure they still do. */
    public static final String SOMEBODY_IN_A = "person-1";
    public static final String SOMEBODY_IN_B = "person-4";

    private Given() {}

    public static Person person(String id, Region region, Kind kind, String language) {
        return new Person(id, "Somebody", "Somewhere", region, kind, language);
    }

    public static StoredAnswer answer(Purpose purpose, Answer answer, Source from, int textVersion) {
        return new StoredAnswer(purpose, answer, from, textVersion, "en", Region.EU, "A", "test 1.0",
                OffsetDateTime.of(2026, 12, 26, 12, 0, 0, 0, ZoneOffset.UTC));
    }
}
