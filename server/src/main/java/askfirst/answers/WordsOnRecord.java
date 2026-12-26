package askfirst.answers;

import askfirst.record.AnswerRecord;
import askfirst.screens.WordsLibrary;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Stops the server from starting when somebody has answered to words that are no longer here. An answer
 * without its question proves nothing.
 */
@Component
public class WordsOnRecord implements ApplicationRunner {

    private final AnswerRecord record;
    private final WordsLibrary words;

    public WordsOnRecord(AnswerRecord record, WordsLibrary words) {
        this.record = record;
        this.words = words;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (int version : record.versionsAnswered()) {
            if (!words.hasVersion(version)) {
                throw new IllegalStateException("People have answered to version " + version + " of the words, and "
                        + "words/" + version + " is gone. Put it back, or throw the answers away with \"make forget\".");
            }
        }
    }
}
