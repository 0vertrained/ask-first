package askfirst.answers;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import askfirst.record.AnswerRecord;
import askfirst.screens.WordsLibrary;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class WordsOnRecordTest {

    @Test
    void theServerDoesNotStartWithoutTheWordsPeopleAnsweredTo() throws IOException {
        WordsLibrary words = new WordsLibrary();

        assertThatCode(() -> new WordsOnRecord(answersTo(1), words).run(null)).doesNotThrowAnyException();
        assertThatThrownBy(() -> new WordsOnRecord(answersTo(1, 7), words).run(null))
                .hasMessageContaining("People have answered to version 7");
    }

    private static AnswerRecord answersTo(Integer... versions) {
        return new AnswerRecord(null) {
            @Override
            public List<Integer> versionsAnswered() {
                return List.of(versions);
            }
        };
    }
}
