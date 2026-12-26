package askfirst.screens;

import askfirst.people.Person;
import askfirst.people.Visitor;
import askfirst.rules.Decision;
import askfirst.rules.Rule;
import askfirst.rules.RuleTable;
import askfirst.types.Action;
import askfirst.types.Answer;
import askfirst.types.Button;
import askfirst.types.Choice;
import askfirst.types.Fact;
import askfirst.types.Facts;
import askfirst.types.Heading;
import askfirst.types.Link;
import askfirst.types.Option;
import askfirst.types.Part;
import askfirst.types.Purpose;
import askfirst.types.Screen;
import askfirst.types.ScreenName;
import askfirst.types.Text;
import askfirst.types.Weight;
import askfirst.types.Why;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Puts together the screen for one person, from the rules for their region, their kind of profile,
 * their language, their test group and what they answered before. The client learns none of that. It
 * gets a list of parts.
 */
@Component
public class ScreenBuilder {

    private final RuleTable rules;
    private final WordsLibrary library;
    private final boolean withNextPart;

    public ScreenBuilder(RuleTable rules, WordsLibrary library, @Value("${ask-first.next-part}") boolean withNextPart) {
        this.rules = rules;
        this.library = library;
        this.withNextPart = withNextPart;
    }

    /** @return the screen, or null if there is nothing to ask when the app opens */
    public Screen build(ScreenName name, Visitor visitor, Map<Purpose, Decision> decisions) {
        Person person = visitor.person();
        int version = library.newestVersion();
        String language = library.languageFor(person.language());
        Words words = library.get(version, language);
        List<Part> parts = switch (name) {
            case OPENING -> opening(person, words, decisions);
            case CHOICES -> choices(visitor, words, decisions);
            case DETAILS -> details(words);
            case FOOTER -> footer(visitor, words, decisions);
        };
        if (parts.isEmpty()) {
            return null;
        }
        return Screen.newBuilder().name(name).textVersion(version).language(language)
                .testGroup(TestGroup.of(person.id())).parts(parts)
                .ifSavingFails(words.buttons().ifSavingFails()).ifNotTaken(words.buttons().ifNotTaken()).build();
    }

    private List<Part> opening(Person person, Words words, Map<Purpose, Decision> decisions) {
        List<Purpose> toAsk = decisions.keySet().stream().filter(p -> decisions.get(p).ask()).toList();
        if (toAsk.isEmpty()) {
            return List.of();
        }
        boolean again = toAsk.stream().anyMatch(p -> decisions.get(p).why() == Why.WORDS_HAVE_CHANGED);
        List<Part> parts = new ArrayList<>();
        parts.add(heading("title", 1, words.opening().heading()));
        parts.add(text("intro", again ? words.opening().askingAgain() : words.opening().text()));
        addNextPart(parts, words);
        for (Purpose purpose : toAsk) {
            parts.add(choice(purpose, person, words, null));
        }
        addDetailsLink(parts, person, words);
        parts.add(button("save", words.buttons().save(), Action.SAVE));
        return parts;
    }

    private List<Part> choices(Visitor visitor, Words words, Map<Purpose, Decision> decisions) {
        Person person = visitor.person();
        List<Purpose> allowed = decisions.keySet().stream()
                .filter(p -> decisions.get(p).why() != Why.NEVER_FOR_CHILDREN).toList();
        if (allowed.isEmpty()) {
            return List.of(heading("title", 1, words.child().heading()), text("intro", words.child().text()),
                    button("back", words.buttons().back(), Action.BACK));
        }
        List<Part> parts = new ArrayList<>();
        parts.add(heading("title", 1, words.choices().heading()));
        parts.add(text("intro", words.choices().text()));
        addNextPart(parts, words);
        for (Purpose purpose : allowed) {
            Decision decision = decisions.get(purpose);
            if (visitor.browserSaysNo() && ruleFor(person, purpose).browserSignalIsANo()) {
                parts.add(text(id(purpose) + "-browser", words.choices().browserSaidNo()));
                continue;
            }
            parts.add(choice(purpose, person, words, decision.answerThatCounts()));
            if (decision.answerThatCounts() == null) {
                parts.add(text(id(purpose) + "-now",
                        decision.on() ? words.choices().onUntilNo() : words.choices().offUntilYes()));
            }
        }
        addDetailsLink(parts, person, words);
        parts.add(button("save", words.buttons().save(), Action.SAVE));
        parts.add(button("back", words.buttons().back(), Action.BACK));
        return parts;
    }

    private List<Part> details(Words words) {
        List<Part> parts = new ArrayList<>();
        parts.add(heading("title", 1, words.details().link()));
        words.questions().forEach((purpose, question) -> {
            parts.add(heading(id(purpose), 2, question.question()));
            for (int i = 0; i < question.whatChanges().size(); i++) {
                parts.add(text(id(purpose) + "-" + (i + 1), question.whatChanges().get(i)));
            }
        });
        parts.add(button("back", words.buttons().back(), Action.BACK));
        return parts;
    }

    /**
     * California wants people to see that their browser's signal was followed, CCPA regulations 7025(c)(6).
     * That holds while the browser sends it, and on their other devices for as long as its no counts.
     */
    private List<Part> footer(Visitor visitor, Words words, Map<Purpose, Decision> decisions) {
        List<Part> parts = new ArrayList<>();
        parts.add(link("choices", words.choices().heading(), ScreenName.CHOICES));
        boolean honored = decisions.entrySet().stream().anyMatch(d -> d.getValue().why() == Why.BROWSER_SAID_NO
                || visitor.browserSaysNo() && ruleFor(visitor.person(), d.getKey()).browserSignalIsANo());
        if (honored) {
            parts.add(text("browser", words.footer().browserSaidNo()));
        }
        return parts;
    }

    /**
     * The test. Group A gets the short question and finds the details behind a link. Group B reads them
     * between the question and the answers.
     */
    private Choice choice(Purpose purpose, Person person, Words words, Answer picked) {
        Words.Question q = words.questions().get(purpose);
        boolean detailsOnScreen = TestGroup.of(person.id()).equals("B");
        return Choice.newBuilder().id(id(purpose)).purpose(purpose)
                .inWords(q.question() + " " + q.yes() + " / " + q.no())
                .question(q.question())
                .details(detailsOnScreen ? q.whatChanges() : List.of())
                .yes(new Option(q.yes(), Weight.PLAIN, picked == Answer.YES))
                .no(new Option(q.no(), Weight.PLAIN, picked == Answer.NO))
                .ifMissing(q.ifMissing())
                .build();
    }

    private void addDetailsLink(List<Part> parts, Person person, Words words) {
        if (TestGroup.of(person.id()).equals("A")) {
            parts.add(link("details", words.details().link(), ScreenName.DETAILS));
        }
    }

    /** A part that today's clients don't know. They show its sentence instead of its table. */
    private void addNextPart(List<Part> parts, Words words) {
        if (withNextPart) {
            List<Fact> rows = words.facts().rows().entrySet().stream()
                    .map(row -> new Fact(row.getKey(), row.getValue())).toList();
            parts.add(new Facts("facts", words.facts().sentence(), rows));
        }
    }

    private Rule ruleFor(Person person, Purpose purpose) {
        return rules.ruleFor(person.region(), person.kind(), purpose);
    }

    private static String id(Purpose purpose) {
        return purpose.name().toLowerCase();
    }

    private static Heading heading(String id, int level, String text) {
        return new Heading(id, text, text, level);
    }

    private static Text text(String id, String text) {
        return new Text(id, text, text);
    }

    private static Link link(String id, String label, ScreenName opens) {
        return new Link(id, label, label, opens);
    }

    private static Button button(String id, String label, Action action) {
        return new Button(id, label, label, action == Action.SAVE ? Weight.STRONG : Weight.PLAIN, action);
    }
}
