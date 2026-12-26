package askfirst.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import askfirst.Given;
import askfirst.people.Kind;
import askfirst.record.StoredAnswer;
import askfirst.types.Answer;
import askfirst.types.Purpose;
import askfirst.types.Region;
import askfirst.types.Source;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * Checks every row of the rules against rules-expected.csv. That table is written by hand and says
 * what should happen, so somebody who knows the law can read it without reading Java.
 */
class DecisionTest {

    private final RuleTable rules = new RuleTable();

    DecisionTest() throws IOException {}

    @ParameterizedTest(name = "{0} {1} {2}")
    @CsvFileSource(resources = "/rules-expected.csv", numLinesToSkip = 1)
    void eachRowDoesWhatTheTableSays(Region region, Kind kind, Purpose purpose, String noAnswerYet, String saidYes,
            String saidNo, String yesToOldWords, String noToOldWords, String noFromTheBrowser,
            String browserSignalIsANo) {
        Rule rule = rules.ruleFor(region, kind, purpose);
        StoredAnswer yes = Given.answer(purpose, Answer.YES, Source.PERSON);
        StoredAnswer no = Given.answer(purpose, Answer.NO, Source.PERSON);
        StoredAnswer fromTheBrowser = Given.answer(purpose, Answer.NO, Source.BROWSER_SIGNAL);

        assertAll(
                () -> assertThat(now(rule, null, false)).as("no answer yet").isEqualTo(noAnswerYet),
                () -> assertThat(now(rule, yes, false)).as("said yes").isEqualTo(saidYes),
                () -> assertThat(now(rule, no, false)).as("said no").isEqualTo(saidNo),
                () -> assertThat(now(rule, yes, true)).as("yes to old words").isEqualTo(yesToOldWords),
                () -> assertThat(now(rule, no, true)).as("no to old words").isEqualTo(noToOldWords),
                () -> assertThat(now(rule, fromTheBrowser, false)).as("no from the browser").isEqualTo(noFromTheBrowser),
                () -> assertThat(rule.browserSignalIsANo() ? "yes" : "no").as("browser signal").isEqualTo(browserSignalIsANo));
    }

    @Test
    void anOldYesIsNoLongerCalledTheirs() throws IOException {
        Rule california = rules.ruleFor(Region.CALIFORNIA, Kind.ADULT, Purpose.ADS);
        StoredAnswer yes = Given.answer(Purpose.ADS, Answer.YES, Source.PERSON);

        assertThat(Decision.about(california, yes, false).answerThatCounts()).isEqualTo(Answer.YES);
        assertThat(Decision.about(california, yes, true).answerThatCounts()).as("it is on, but not because of that yes").isNull();
    }

    /** "on", "off", or "asks" for off and waiting for an answer. */
    private static String now(Rule rule, StoredAnswer newest, boolean wordsHaveChanged) {
        Decision decision = Decision.about(rule, newest, wordsHaveChanged);
        if (decision.ask()) {
            assertThat(decision.on()).as("nothing is on while we still ask").isFalse();
            return "asks";
        }
        return decision.on() ? "on" : "off";
    }
}
