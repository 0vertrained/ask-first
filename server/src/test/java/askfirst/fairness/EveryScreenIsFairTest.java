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
import askfirst.types.Answer;
import askfirst.types.Choice;
import askfirst.types.FairnessRule;
import askfirst.types.Option;
import askfirst.types.Part;
import askfirst.types.Problem;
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
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Builds every screen there can be and sends it through the fairness check: every region, kind of
 * profile, language, test group, earlier answer and browser signal. This test is part of every build,
 * so a release with an unfair screen can't be made.
 */
class EveryScreenIsFairTest {

    /** A screen together with what the check needs to know about it. */
    private record Case(String name, Screen screen, Map<Purpose, StoredAnswer> newest, Words words) {

        List<Problem> problems() {
            return FairnessCheck.problems(screen, newest, words);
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
                    first.problems().stream().map(p -> p.getRule() + ": " + p.getInWords()).distinct().toList());
        }
        System.out.printf("%,d screens checked, all fair%n", everyScreen.size());
    }

    /** A check that never says no proves nothing. So each real screen with a question is made unfair and has to be refused. */
    @Test
    void everyScreenIsRefusedOnceItIsMadeUnfair() {
        List<Case> withQuestions = everyScreen.stream().filter(c -> FairnessCheck.presses(c.screen()) != null).toList();
        assertThat(withQuestions).isNotEmpty();
        for (Case c : withQuestions) {
            assertThat(rulesBrokenBy(c, options -> options.subList(0, 1)))
                    .as("without a no: " + c.name()).contains(FairnessRule.NO_IS_MISSING);
            assertThat(rulesBrokenBy(c, options -> List.of(strong(options.get(0)), options.get(1))))
                    .as("with a louder yes: " + c.name()).contains(FairnessRule.NO_LOOKS_WEAKER);
            assertThat(rulesBrokenBy(c, options -> List.of(options.get(0), labeled(options.get(1), "Maybe later"))))
                    .as("with a later instead of a no: " + c.name()).contains(FairnessRule.NO_IS_NOT_A_NO);
        }
        List<Case> notAnswered = withQuestions.stream().filter(c -> c.newest().isEmpty()).toList();
        assertThat(notAnswered).isNotEmpty();
        for (Case c : notAnswered) {
            assertThat(rulesBrokenBy(c, options -> List.of(picked(options.get(0)), options.get(1))))
                    .as("with a marked yes: " + c.name()).contains(FairnessRule.ANSWER_PICKED_IN_ADVANCE);
        }
    }

    private static List<FairnessRule> rulesBrokenBy(Case c, UnaryOperator<List<Option>> change) {
        List<Part> parts = new ArrayList<>(c.screen().getParts());
        parts.replaceAll(part -> part instanceof Choice q
                ? new Choice(q.getId(), q.getInWords(), q.getPurpose(), q.getQuestion(), q.getDetails(),
                        change.apply(q.getOptions()), q.getIfMissing())
                : part);
        Screen unfair = Screen.newBuilder().parts(parts).build();
        return FairnessCheck.problems(unfair, c.newest(), c.words()).stream().map(Problem::getRule).toList();
    }

    private static Option strong(Option o) {
        return new Option(o.getAnswer(), o.getLabel(), Weight.STRONG, o.getPicked());
    }

    private static Option labeled(Option o, String label) {
        return new Option(o.getAnswer(), label, o.getWeight(), o.getPicked());
    }

    private static Option picked(Option o) {
        return new Option(o.getAnswer(), o.getLabel(), o.getWeight(), true);
    }

    private List<Case> everyScreen() {
        List<Case> all = new ArrayList<>();
        for (boolean withNextPart : new boolean[] {false, true}) {
            ScreenBuilder builder = new ScreenBuilder(rules, library, withNextPart);
            for (Region region : Region.values()) {
                for (Kind kind : Kind.values()) {
                    for (String language : library.languages()) {
                        for (String id : List.of(Given.SOMEBODY_IN_A, Given.SOMEBODY_IN_B)) {
                            Person person = Given.person(id, region, kind, language);
                            for (Map<Purpose, StoredAnswer> newest : everyRecord()) {
                                for (boolean browserSaysNo : new boolean[] {false, true}) {
                                    for (ScreenName name : ScreenName.values()) {
                                        addCase(all, builder, name, new Visitor(person, browserSaysNo), newest);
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

    private void addCase(List<Case> all, ScreenBuilder builder, ScreenName name, Visitor visitor,
            Map<Purpose, StoredAnswer> newest) {
        Person p = visitor.person();
        Map<Purpose, Decision> decisions = new EnumMap<>(Purpose.class);
        for (Purpose purpose : Purpose.values()) {
            StoredAnswer answer = newest.get(purpose);
            boolean wordsHaveChanged = answer != null && answer.textVersion() < library.newestVersion();
            decisions.put(purpose, Decision.about(rules.ruleFor(p.region(), p.kind(), purpose), answer, wordsHaveChanged));
        }
        Screen screen = builder.build(name, visitor, decisions);
        if (screen != null) {
            String who = p.kind() + " in " + p.region() + " in " + p.language() + ", group " + screen.getTestGroup();
            String said = newest.values().stream().map(a -> a.answer() + " to " + a.purpose()).collect(Collectors.joining(" and "));
            all.add(new Case(name + " for " + who + ", who said " + (said.isEmpty() ? "nothing yet" : said), screen, newest,
                    library.get(library.newestVersion(), p.language())));
        }
    }

    /** Nothing, yes and no for each purpose, to today's words and to older ones. */
    private List<Map<Purpose, StoredAnswer>> everyRecord() {
        int today = library.newestVersion();
        List<Map<Purpose, StoredAnswer>> all = new ArrayList<>();
        for (Answer ads : new Answer[] {null, Answer.YES, Answer.NO}) {
            for (Answer measurement : new Answer[] {null, Answer.YES, Answer.NO}) {
                for (int version : new int[] {today - 1, today}) {
                    Map<Purpose, StoredAnswer> record = new EnumMap<>(Purpose.class);
                    if (ads != null) {
                        record.put(Purpose.ADS, Given.answer(Purpose.ADS, ads, Source.PERSON, version));
                    }
                    if (measurement != null) {
                        record.put(Purpose.MEASUREMENT, Given.answer(Purpose.MEASUREMENT, measurement, Source.PERSON, version));
                    }
                    all.add(record);
                }
            }
        }
        return all;
    }
}
