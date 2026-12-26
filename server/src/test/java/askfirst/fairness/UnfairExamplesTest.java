package askfirst.fairness;

import static org.assertj.core.api.Assertions.assertThat;

import askfirst.demo.UnfairExamples;
import askfirst.screens.WordsLibrary;
import askfirst.types.FairnessRule;
import askfirst.types.Problem;
import askfirst.types.RefusedExample;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Each example on the demo page breaks exactly the one rule it was made to break. */
class UnfairExamplesTest {

    @Test
    void eachExampleIsRefusedForItsOwnReason() throws IOException {
        List<RefusedExample> examples = new UnfairExamples(new WordsLibrary()).all();

        assertThat(examples).extracting(e -> e.getProblems().stream().map(Problem::getRule).toList()).containsExactly(
                List.of(FairnessRule.ANSWER_PICKED_IN_ADVANCE),
                List.of(FairnessRule.NO_IS_MISSING),
                List.of(FairnessRule.NO_TAKES_MORE_PRESSES),
                List.of(FairnessRule.NO_LOOKS_WEAKER),
                List.of(FairnessRule.NO_IS_NOT_A_NO));
    }

    @Test
    void withoutItsFlawEachExamplePasses() throws IOException {
        WordsLibrary library = new WordsLibrary();

        assertThat(new UnfairExamples(library).all()).allSatisfy(e -> assertThat(
                FairnessCheck.problems(e.getFixed(), Map.of(), library.get(library.newestVersion(), "en"))).isEmpty());
    }

    @Test
    void thePressesAreCounted() throws IOException {
        List<RefusedExample> examples = new UnfairExamples(new WordsLibrary()).all();

        assertThat(FairnessCheck.presses(examples.get(1).getScreen())).satisfies(p -> {
            assertThat(p.getYes()).isEqualTo(1);
            assertThat(p.getNo()).as("there is no way to say no").isNull();
        });
        assertThat(FairnessCheck.presses(examples.get(2).getScreen())).satisfies(p -> {
            assertThat(p.getYes()).isEqualTo(1);
            assertThat(p.getNo()).isEqualTo(2);
        });
    }
}
