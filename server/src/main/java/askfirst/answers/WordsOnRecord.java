package askfirst.answers;

import askfirst.record.Tickets;
import askfirst.screens.WordsLibrary;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Stops the server from starting when somebody was asked with words that are no longer here. An answer
 * without its question proves nothing.
 */
@Component
public class WordsOnRecord implements ApplicationRunner {

    private final Tickets tickets;
    private final WordsLibrary words;

    public WordsOnRecord(Tickets tickets, WordsLibrary words) {
        this.tickets = tickets;
        this.words = words;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (int version : tickets.versionsShown()) {
            if (!words.hasVersion(version)) {
                throw new IllegalStateException("People were asked with version " + version + " of the words, and "
                        + "words/" + version + " is gone. Put it back, or throw the record away with \"make forget\".");
            }
        }
    }
}
