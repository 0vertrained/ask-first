package askfirst.record;

import askfirst.types.Answer;
import askfirst.types.Purpose;
import askfirst.types.Region;
import askfirst.types.Source;
import java.time.OffsetDateTime;

/** One row of the record: an answer and everything needed to show later how it was given. */
public record StoredAnswer(
        Purpose purpose,
        Answer answer,
        Source cameFrom,
        int textVersion,
        String language,
        Region region,
        String testGroup,
        String client,
        OffsetDateTime savedAt) {}
