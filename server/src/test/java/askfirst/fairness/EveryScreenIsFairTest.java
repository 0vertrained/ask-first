package askfirst.fairness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import askfirst.Given;
import askfirst.people.Kind;
import askfirst.people.Person;
import askfirst.people.Visitor;
import askfirst.record.StoredAnswer;
import askfirst.rules.Decision;
import askfirst.rules.RuleTable;
import askfirst.screens.ScreenBuilder;
import askfirst.screens.Words;
import askfirst.screens.WordsLibrary;
import askfirst.types.Action;
import askfirst.types.Answer;
import askfirst.types.Button;
import askfirst.types.Choice;
import askfirst.types.Option;
import askfirst.types.Part;
import askfirst.types.Purpose;
import askfirst.types.Region;
import askfirst.types.Screen;
import askfirst.types.ScreenName;
import askfirst.types.Source;
import askfirst.types.Weight;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;

/**
 * Builds every screen there can be and sends it through the fairness check: every region, kind of
 * profile, language, test group, browser signal and every history of answers. This test is part of
 * every build, so a release with an unfair screen can't be made.
 */
class EveryScreenIsFairTest {

    /** What somebody said about one purpose before, and whether the words have changed since. */
    private enum History {
        NOTHING(null, null, false),
        YES(Answer.YES, Source.PERSON, false),
        NO(Answer.NO, Source.PERSON, false),
        NO_FROM_THE_BROWSER(Answer.NO, Source.BROWSER_SIGNAL, false),
        YES_TO_OLD_WORDS(Answer.YES, Source.PERSON, true),
        NO_TO_OLD_WORDS(Answer.NO, Source.PERSON, true);

        private final Answer answer;
        private final Source from;
        private final boolean wordsHaveChanged;

        History(Answer answer, Source from, boolean wordsHaveChanged) {
            this.answer = answer;
            this.from = from;
            this.wordsHaveChanged = wordsHaveChanged;
        }
    }

    /** A screen together with what the check needs to know about it. */
    private record Case(String name, List<Part> parts, Map<Purpose, Answer> theirAnswers, Words words) {

        List<Problem> problems() {
            return FairnessCheck.problems(parts, theirAnswers, words);
        }
    }

    private final RuleTable rules = new RuleTable();
    private final WordsLibrary library = new WordsLibrary();
    private final List<Case> everyScreen = everyScreen();

    EveryScreenIsFairTest() throws IOException {}

    @Test
    void noScreenBreaksARule() {
        assertThat(everyScreen).hasSizeGreaterThan(1000);
        List<Case> unfair = everyScreen.stream().filter(c -> !c.problems().isEmpty()).toList();
        if (!unfair.isEmpty()) {
            Case first = unfair.getFirst();
            fail("%,d of %,d screens are unfair. The first is %s. %s", unfair.size(), everyScreen.size(), first.name(),
                    first.problems().stream().map(p -> p.rule() + ": " + p.inWords()).distinct().toList());
        }
        System.out.printf("%,d screens checked, all fair%n", everyScreen.size());
    }

    /** A check that never says no proves nothing. So each real screen with a question is made unfair and has to be refused. */
    @Test
    void everyScreenIsRefusedOnceItIsMadeUnfair() {
        List<Case> withQuestions = everyScreen.stream().filter(c -> c.parts().stream().anyMatch(Choice.class::isInstance)).toList();
        assertThat(withQuestions).isNotEmpty();
        for (Case c : withQuestions) {
            expect(FairnessRule.NO_LOOKS_WEAKER, c, "with a louder yes", eachChoice(q -> with(q, loud(q.getYes()), q.getNo())));
            expect(FairnessRule.NO_IS_NOT_A_NO, c, "with a later instead of a no",
                    eachChoice(q -> with(q, q.getYes(), new Option("Maybe later", Weight.PLAIN, false))));
            expect(FairnessRule.NO_TAKES_MORE_PRESSES, c, "with a shortcut for yes", parts -> {
                List<Part> more = new ArrayList<>(parts);
                more.add(new Button("all", "Yes to all", "Yes to all", Weight.PLAIN, Action.YES_TO_ALL));
                return more;
            });
            expect(FairnessRule.NO_IS_MISSING, c, "with nothing but a yes",
                    parts -> List.of(new Button("all", "Accept all", "Accept all", Weight.PLAIN, Action.YES_TO_ALL)));
        }
        List<Case> notAnswered = withQuestions.stream().filter(c -> c.theirAnswers().isEmpty()).toList();
        assertThat(notAnswered).isNotEmpty();
        for (Case c : notAnswered) {
            expect(FairnessRule.ANSWER_PICKED_IN_ADVANCE, c, "with a marked yes", eachChoice(q -> with(q, marked(q.getYes()), q.getNo())));
        }
    }

    private static void expect(FairnessRule rule, Case c, String change, UnaryOperator<List<Part>> makeUnfair) {
        Case unfair = new Case(c.name(), makeUnfair.apply(c.parts()), c.theirAnswers(), c.words());
        assertThat(unfair.problems()).as(change + ": " + c.name()).extracting(Problem::rule).contains(rule);
    }

    private static UnaryOperator<List<Part>> eachChoice(UnaryOperator<Choice> change) {
        return parts -> parts.stream().map(part -> part instanceof Choice choice ? change.apply(choice) : part).toList();
    }

    private static Choice with(Choice q, Option yes, Option no) {
        return new Choice(q.getId(), q.getInWords(), q.getPurpose(), q.getQuestion(), q.getDetails(), yes, no, q.getIfMissing());
    }

    private static Option loud(Option o) {
        return new Option(o.getLabel(), Weight.STRONG, o.getPicked());
    }

    private static Option marked(Option o) {
        return new Option(o.getLabel(), o.getWeight(), true);
    }

    private List<Case> everyScreen() {
        List<Case> all = new ArrayList<>();
        for (boolean withNextPart : new boolean[] {false, true}) {
            ScreenBuilder builder = new ScreenBuilder(rules, library, withNextPart);
            for (Region region : Region.values()) {
                for (Kind kind : Kind.values()) {
                    for (String language : library.languages()) {
                        for (String id : List.of(Given.SOMEBODY_IN_A, Given.SOMEBODY_IN_B)) {
                            for (boolean browserSaysNo : new boolean[] {false, true}) {
                                Visitor visitor = new Visitor(Given.person(id, region, kind, language), browserSaysNo);
                                for (History ads : History.values()) {
                                    for (History measurement : History.values()) {
                                        addScreens(all, builder, visitor, ads, measurement);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return all;
    }

    private void addScreens(List<Case> all, ScreenBuilder builder, Visitor visitor, History ads, History measurement) {
        Person p = visitor.person();
        Map<Purpose, Decision> decisions = new EnumMap<>(Purpose.class);
        decisions.put(Purpose.ADS, decision(p, Purpose.ADS, ads));
        decisions.put(Purpose.MEASUREMENT, decision(p, Purpose.MEASUREMENT, measurement));
        Map<Purpose, Answer> theirAnswers = new EnumMap<>(Purpose.class);
        decisions.forEach((purpose, decision) -> {
            if (decision.answerThatCounts() != null) {
                theirAnswers.put(purpose, decision.answerThatCounts());
            }
        });
        for (ScreenName name : ScreenName.values()) {
            Screen screen = builder.build(name, visitor, decisions);
            if (screen != null) {
                all.add(new Case(name + " for " + p.kind() + " in " + p.region() + " in " + p.language() + ", group "
                        + screen.getTestGroup() + ", ads " + ads + ", buttons " + measurement,
                        screen.getParts(), theirAnswers, library.get(library.newestVersion(), p.language())));
            }
        }
    }

    private Decision decision(Person p, Purpose purpose, History history) {
        StoredAnswer newest = history.answer == null ? null : Given.answer(purpose, history.answer, history.from);
        return Decision.about(rules.ruleFor(p.region(), p.kind(), purpose), newest, history.wordsHaveChanged);
    }
}
