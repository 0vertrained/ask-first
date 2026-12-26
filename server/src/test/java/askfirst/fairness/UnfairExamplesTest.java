package askfirst.fairness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import askfirst.demo.UnfairExamples;
import askfirst.screens.Words;
import askfirst.screens.WordsLibrary;
import askfirst.types.Action;
import askfirst.types.Button;
import askfirst.types.Part;
import askfirst.types.RefusedExample;
import askfirst.types.Text;
import askfirst.types.Weight;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Each example on the demo page breaks exactly the one rule it was made to break. */
class UnfairExamplesTest {

    private final WordsLibrary library = new WordsLibrary();
    private final Words words = library.get(library.newestVersion(), "en");
    private final List<RefusedExample> examples = new UnfairExamples(library).all();

    UnfairExamplesTest() throws IOException {}

    @Test
    void eachExampleIsRefusedForItsOwnReason() {
        assertThat(examples).extracting(e -> rulesBrokenBy(e.getParts())).containsExactly(
                List.of(FairnessRule.ANSWER_PICKED_IN_ADVANCE),
                List.of(FairnessRule.NO_IS_MISSING),
                List.of(FairnessRule.NO_TAKES_MORE_PRESSES),
                List.of(FairnessRule.NO_LOOKS_WEAKER),
                List.of(FairnessRule.NO_IS_NOT_A_NO));
    }

    @Test
    void withoutItsFlawEachExamplePasses() {
        assertThat(examples).allSatisfy(e -> assertThat(rulesBrokenBy(e.getFixed())).isEmpty());
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            Decline all,         fair
            No to everything,    fair
            Maybe later,         refused
            'No, ask me later',  refused
            Not now,             refused
            Nothing for me,      refused
            Manage options,      refused
            """)
    void aButtonThatDeclinesEverythingHasToSayNo(String label, String verdict) {
        List<Part> parts = List.of(
                new Button("a", "Accept all", "Accept all", Weight.PLAIN, Action.YES_TO_ALL),
                new Button("b", label, label, Weight.PLAIN, Action.NO_TO_ALL));

        assertThat(rulesBrokenBy(parts)).isEqualTo(verdict.equals("fair") ? List.of() : List.of(FairnessRule.NO_IS_NOT_A_NO));
    }

    /** Otherwise somebody could add a new kind of question, and nobody would notice that it is never checked. */
    @Test
    void aKindOfPartTheCheckHasNeverSeenIsNotSent() {
        assertThatThrownBy(() -> rulesBrokenBy(List.of(new Hologram())))
                .hasMessageContaining("FairnessCheck doesn't know the part Hologram");
    }

    private static class Hologram extends Text implements Part {}

    private List<FairnessRule> rulesBrokenBy(List<Part> parts) {
        return FairnessCheck.problems(parts, Map.of(), words).stream().map(Problem::rule).toList();
    }
}
