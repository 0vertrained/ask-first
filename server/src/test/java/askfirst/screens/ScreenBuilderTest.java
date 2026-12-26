package askfirst.screens;

import static org.assertj.core.api.Assertions.assertThat;

import askfirst.Given;
import askfirst.people.Kind;
import askfirst.people.Person;
import askfirst.people.Visitor;
import askfirst.record.StoredAnswer;
import askfirst.rules.Decision;
import askfirst.rules.RuleTable;
import askfirst.types.Answer;
import askfirst.types.Choice;
import askfirst.types.Link;
import askfirst.types.Option;
import askfirst.types.Part;
import askfirst.types.Purpose;
import askfirst.types.Region;
import askfirst.types.Screen;
import askfirst.types.ScreenName;
import askfirst.types.Source;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Who gets which screen. */
class ScreenBuilderTest {

    private static final StoredAnswer NO_TO_ADS_FROM_THE_BROWSER =
            Given.answer(Purpose.ADS, Answer.NO, Source.BROWSER_SIGNAL);

    private final RuleTable rules = new RuleTable();
    private final WordsLibrary library = new WordsLibrary();
    private final ScreenBuilder builder = new ScreenBuilder(rules, library, false);

    ScreenBuilderTest() throws IOException {}

    @ParameterizedTest
    @EnumSource(Region.class)
    void aChildIsNeverAskedAnything(Region region) {
        Person child = Given.person("child", region, Kind.CHILD, "en");

        assertThat(screen(ScreenName.OPENING, child)).isNull();
        assertThat(questions(screen(ScreenName.CHOICES, child))).isEmpty();
    }

    @Test
    void anAdultInTheEuIsAskedWhenTheAppOpens() {
        Screen screen = screen(ScreenName.OPENING, Given.person("x", Region.EU, Kind.ADULT, "de"));

        assertThat(questions(screen)).containsExactly(Purpose.ADS, Purpose.MEASUREMENT);
        assertThat(screen.getLanguage()).isEqualTo("de");
    }

    @Test
    void anAdultInCaliforniaIsNotStoppedWhenTheAppOpensButCanAlwaysChoose() {
        Person person = Given.person("x", Region.CALIFORNIA, Kind.ADULT, "en");

        assertThat(screen(ScreenName.OPENING, person)).isNull();
        assertThat(questions(screen(ScreenName.CHOICES, person))).containsExactly(Purpose.ADS, Purpose.MEASUREMENT);
        assertThat(words(screen(ScreenName.CHOICES, person))).contains("This is on until you say no.");
    }

    @Test
    void whenTheBrowserSaysNoTheQuestionAboutAdsIsGoneAndTheFooterSaysWhy() {
        Person person = Given.person("x", Region.CALIFORNIA, Kind.ADULT, "en");

        Screen choices = screen(ScreenName.CHOICES, new Visitor(person, true), NO_TO_ADS_FROM_THE_BROWSER);
        Screen footer = screen(ScreenName.FOOTER, new Visitor(person, true), NO_TO_ADS_FROM_THE_BROWSER);

        assertThat(questions(choices)).containsExactly(Purpose.MEASUREMENT);
        assertThat(words(footer)).contains("Opt-out request honored");
    }

    /** She said no herself before she switched the signal on. She still has to see that it is followed. */
    @Test
    void theFooterAlsoSaysSoWhenThePersonHadAlreadySaidNo() {
        Person person = Given.person("x", Region.CALIFORNIA, Kind.ADULT, "en");
        StoredAnswer herOwnNo = Given.answer(Purpose.ADS, Answer.NO, Source.PERSON);

        assertThat(words(screen(ScreenName.FOOTER, new Visitor(person, true), herOwnNo))).contains("Opt-out request honored");
        assertThat(words(screen(ScreenName.FOOTER, new Visitor(person, false), herOwnNo))).doesNotContain("Opt-out request honored");
    }

    @Test
    void outsideCaliforniaTheSignalChangesNothing() {
        Person person = Given.person("x", Region.EU, Kind.ADULT, "en");

        assertThat(questions(screen(ScreenName.CHOICES, new Visitor(person, true)))).hasSize(2);
        assertThat(words(screen(ScreenName.FOOTER, new Visitor(person, true)))).hasSize(1);
    }

    @Test
    void theTwoTestGroupsReadTheSameWordsInDifferentPlaces() {
        Screen a = screen(ScreenName.OPENING, Given.person(Given.SOMEBODY_IN_A, Region.EU, Kind.ADULT, "en"));
        Screen b = screen(ScreenName.OPENING, Given.person(Given.SOMEBODY_IN_B, Region.EU, Kind.ADULT, "en"));

        assertThat(a.getParts()).hasAtLeastOneElementOfType(Link.class);
        assertThat(firstChoice(a).getDetails()).isEmpty();
        assertThat(b.getParts()).doesNotHaveAnyElementsOfTypes(Link.class);
        assertThat(firstChoice(b).getDetails()).hasSize(3);
        assertThat(firstChoice(a).getYes()).isEqualTo(firstChoice(b).getYes());
        assertThat(firstChoice(a).getNo()).isEqualTo(firstChoice(b).getNo());
    }

    @Test
    void whenTheWordsHaveChangedPeopleAreAskedAgainAndToldWhy() {
        Visitor visitor = new Visitor(Given.person("x", Region.EU, Kind.ADULT, "en"), false);
        Decision changed = Decision.about(rules.ruleFor(Region.EU, Kind.ADULT, Purpose.ADS),
                Given.answer(Purpose.ADS, Answer.YES, Source.PERSON), true);
        Decision unchanged = Decision.about(rules.ruleFor(Region.EU, Kind.ADULT, Purpose.MEASUREMENT),
                Given.answer(Purpose.MEASUREMENT, Answer.YES, Source.PERSON), false);

        Screen screen = builder.build(ScreenName.OPENING, visitor,
                new EnumMap<>(Map.of(Purpose.ADS, changed, Purpose.MEASUREMENT, unchanged)));

        assertThat(questions(screen)).as("only what the new words are about").containsExactly(Purpose.ADS);
        assertThat(words(screen).get(1)).startsWith("We now use your data in a different way");
        assertThat(marked(screen)).as("the old yes isn't marked").isEmpty();
    }

    @Test
    void onlyTheirOwnAnswerIsMarked() {
        Person person = Given.person("x", Region.EU, Kind.ADULT, "en");
        StoredAnswer yes = Given.answer(Purpose.ADS, Answer.YES, Source.PERSON);

        Screen before = screen(ScreenName.CHOICES, person);
        Screen after = screen(ScreenName.CHOICES, new Visitor(person, false), yes);

        assertThat(marked(before)).isEmpty();
        assertThat(marked(after)).containsExactly("Yes, tell them");
    }

    private Screen screen(ScreenName name, Person person) {
        return screen(name, new Visitor(person, false));
    }

    private Screen screen(ScreenName name, Visitor visitor, StoredAnswer... record) {
        Map<Purpose, StoredAnswer> newest = new EnumMap<>(Purpose.class);
        for (StoredAnswer answer : record) {
            newest.put(answer.purpose(), answer);
        }
        Map<Purpose, Decision> decisions = new EnumMap<>(Purpose.class);
        for (Purpose purpose : Purpose.values()) {
            decisions.put(purpose, Decision.about(
                    rules.ruleFor(visitor.person().region(), visitor.person().kind(), purpose), newest.get(purpose), false));
        }
        return builder.build(name, visitor, decisions);
    }

    private static Choice firstChoice(Screen screen) {
        return screen.getParts().stream().filter(Choice.class::isInstance).map(Choice.class::cast).findFirst().orElseThrow();
    }

    /** The labels of all answers that are marked. */
    private static List<String> marked(Screen screen) {
        return screen.getParts().stream().filter(Choice.class::isInstance).map(Choice.class::cast)
                .flatMap(c -> Stream.of(c.getYes(), c.getNo())).filter(Option::getPicked).map(Option::getLabel).toList();
    }

    private static List<Purpose> questions(Screen screen) {
        return screen.getParts().stream().filter(Choice.class::isInstance).map(c -> ((Choice) c).getPurpose()).toList();
    }

    private static List<String> words(Screen screen) {
        return screen.getParts().stream().map(Part::getInWords).toList();
    }
}
