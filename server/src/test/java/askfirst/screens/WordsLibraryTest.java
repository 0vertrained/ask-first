package askfirst.screens;

import static org.assertj.core.api.Assertions.assertThat;

import askfirst.types.Purpose;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class WordsLibraryTest {

    private final WordsLibrary library = new WordsLibrary("words-in-two-versions");

    WordsLibraryTest() throws IOException {}

    @Test
    void onlyTheQuestionThatChangedIsAskedAgain() {
        assertThat(library.newestVersion()).isEqualTo(2);
        assertThat(library.changedSince(1, "en", Purpose.ADS)).isTrue();
        assertThat(library.changedSince(1, "en", Purpose.MEASUREMENT)).isFalse();
        assertThat(library.changedSince(2, "en", Purpose.ADS)).isFalse();
    }

    @Test
    void theRecordCanStillShowTheOldWords() {
        assertThat(library.get(1, "en").questions().get(Purpose.ADS).question()).endsWith("what you watch?");
        assertThat(library.get(2, "en").questions().get(Purpose.ADS).question()).endsWith("what you watch and search for?");
    }

    @Test
    void somebodyWhoseLanguageWeDontHaveReadsEnglish() throws IOException {
        assertThat(new WordsLibrary().languageFor("fr")).isEqualTo("en");
        assertThat(new WordsLibrary().languageFor("de")).isEqualTo("de");
    }
}
