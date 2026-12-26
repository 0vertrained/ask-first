package askfirst.answers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import askfirst.Given;
import askfirst.people.Kind;
import askfirst.people.Person;
import askfirst.people.Visitor;
import askfirst.record.AnswerRecord;
import askfirst.record.StoredAnswer;
import askfirst.record.Ticket;
import askfirst.record.Tickets;
import askfirst.rules.RuleTable;
import askfirst.screens.WordsLibrary;
import askfirst.types.Answer;
import askfirst.types.AnswerInput;
import askfirst.types.Purpose;
import askfirst.types.Region;
import askfirst.types.SaveAnswersInput;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * A screen can stay open for weeks, on a TV above all. By now there are new words about ads and the same
 * words about buttons, and somebody answers the old screen.
 */
class AnswersTest {

    private static final UUID OLD_TICKET = UUID.randomUUID();

    private final Visitor carmen = new Visitor(Given.person("carmen", Region.CALIFORNIA, Kind.ADULT, "en"), false);
    private final List<StoredAnswer> stored = new ArrayList<>();
    private final Answers answers = new Answers(remembering(stored), withOneOldTicket(), new RuleTable(),
            new WordsLibrary("words-in-two-versions"));

    AnswersTest() throws IOException {}

    @Test
    void aYesToOldWordsIsRefused() {
        assertThatThrownBy(() -> answers.save(carmen, submission(Purpose.ADS, Answer.YES)))
                .hasMessageContaining("says something else by now");
        assertThat(stored).isEmpty();
    }

    @Test
    void aNoIsTakenFromAnyScreenHoweverOld() {
        assertThat(answers.save(carmen, submission(Purpose.ADS, Answer.NO))).isEqualTo(1);
    }

    @Test
    void aYesCountsWhereTheWordsAreStillTheSame() {
        assertThat(answers.save(carmen, submission(Purpose.MEASUREMENT, Answer.YES))).isEqualTo(1);
    }

    private static SaveAnswersInput submission(Purpose purpose, Answer answer) {
        return SaveAnswersInput.newBuilder().ticket(OLD_TICKET.toString()).submissionId(UUID.randomUUID().toString())
                .client("tv 1.0").answers(List.of(new AnswerInput(purpose, answer))).build();
    }

    private static Tickets withOneOldTicket() {
        return new Tickets(null) {
            @Override
            public Optional<Ticket> find(Person person, UUID id) {
                return Optional.of(new Ticket(OLD_TICKET, "CHOICES", Set.of(Purpose.values()), 1, "en", "A", OffsetDateTime.now()));
            }
        };
    }

    private static AnswerRecord remembering(List<StoredAnswer> stored) {
        return new AnswerRecord(null) {
            @Override
            public boolean add(Person person, UUID submission, StoredAnswer answer) {
                return stored.add(answer);
            }
        };
    }
}
