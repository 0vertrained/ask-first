package askfirst.screens;

import static org.assertj.core.api.Assertions.assertThat;

import askfirst.Given;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class TestGroupTest {

    private static final List<String> PEOPLE = IntStream.range(0, 10_000).mapToObj(i -> "somebody-" + i).toList();

    @Test
    void thePeopleUsedInOtherTestsAreStillInTheirGroups() {
        assertThat(TestGroup.of(Given.SOMEBODY_IN_A)).isEqualTo("A");
        assertThat(TestGroup.of(Given.SOMEBODY_IN_B)).isEqualTo("B");
    }

    @Test
    void aboutHalfOfThePeopleLandInEachGroup() {
        assertThat(PEOPLE.stream().filter(p -> TestGroup.of(p).equals("A")).count()).isBetween(4_800L, 5_200L);
    }

    /** Otherwise group A of this test would also be group A of the next one, and the first test would colour the second. */
    @Test
    void theNextTestSplitsPeopleAnew() {
        List<String> groupA = PEOPLE.stream().filter(p -> TestGroup.of("this-test", p).equals("A")).toList();

        long inAAgain = groupA.stream().filter(p -> TestGroup.of("next-test", p).equals("A")).count();

        assertThat((double) inAAgain / groupA.size()).isBetween(0.46, 0.54);
    }
}
