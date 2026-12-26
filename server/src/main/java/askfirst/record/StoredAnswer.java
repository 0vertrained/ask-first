package askfirst.record;

import askfirst.types.Answer;
import askfirst.types.Purpose;
import askfirst.types.Region;
import askfirst.types.RuleMode;
import askfirst.types.Source;
import java.time.OffsetDateTime;

/**
 * One row of the record: an answer and everything needed to show later how it was given.
 *
 * @param ticket the screen that was answered, or null if the browser said no
 */
public record StoredAnswer(
        Purpose purpose,
        Answer answer,
        Source cameFrom,
        Ticket ticket,
        Region region,
        RuleMode rule,
        String client,
        OffsetDateTime savedAt) {}
