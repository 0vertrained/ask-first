package askfirst.record;

import askfirst.types.Purpose;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/** One screen that was handed out: what it asked, in which words, in which language and when. */
public record Ticket(
        UUID id,
        String screen,
        Set<Purpose> purposes,
        int textVersion,
        String language,
        String testGroup,
        OffsetDateTime shownAt) {}
