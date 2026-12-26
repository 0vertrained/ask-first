package askfirst.answers;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import askfirst.record.Tickets;
import askfirst.screens.WordsLibrary;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class WordsOnRecordTest {

    @Test
    void theServerDoesNotStartWithoutTheWordsPeopleWereAskedWith() throws IOException {
        WordsLibrary words = new WordsLibrary();

        assertThatCode(() -> new WordsOnRecord(ticketsWith(1), words).run(null)).doesNotThrowAnyException();
        assertThatThrownBy(() -> new WordsOnRecord(ticketsWith(1, 7), words).run(null))
                .hasMessageContaining("People were asked with version 7");
    }

    private static Tickets ticketsWith(Integer... versions) {
        return new Tickets(null) {
            @Override
            public List<Integer> versionsShown() {
                return List.of(versions);
            }
        };
    }
}
