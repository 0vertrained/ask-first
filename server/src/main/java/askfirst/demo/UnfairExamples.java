package askfirst.demo;

import askfirst.fairness.FairnessCheck;
import askfirst.screens.Words;
import askfirst.screens.WordsLibrary;
import askfirst.types.Action;
import askfirst.types.Button;
import askfirst.types.Choice;
import askfirst.types.Heading;
import askfirst.types.Link;
import askfirst.types.Option;
import askfirst.types.Part;
import askfirst.types.Purpose;
import askfirst.types.RefusedBecause;
import askfirst.types.RefusedExample;
import askfirst.types.ScreenName;
import askfirst.types.Weight;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Five unfair screens, each built to break one rule, and next to each the same screen without the
 * flaw. The demo page shows both. The tests make sure that the first is refused for its own reason and
 * that the second passes.
 */
@Component
public class UnfairExamples {

    private final Words words;
    private final Words.Question ads;

    public UnfairExamples(WordsLibrary library) {
        this.words = library.get(library.newestVersion(), "en");
        this.ads = words.questions().get(Purpose.ADS);
    }

    public List<RefusedExample> all() {
        Option yes = new Option(ads.yes(), Weight.PLAIN, false);
        Option no = new Option(ads.no(), Weight.PLAIN, false);
        Option markedYes = new Option(ads.yes(), Weight.PLAIN, true);
        Option loudYes = new Option(ads.yes(), Weight.STRONG, false);
        Option later = new Option("Maybe later", Weight.PLAIN, false);
        Button save = button(words.buttons().save(), Weight.PLAIN, Action.SAVE);
        Button acceptAll = button("Accept all", Weight.STRONG, Action.YES_TO_ALL);
        Button yesToEverything = button("Yes to everything", Weight.PLAIN, Action.YES_TO_ALL);
        Link more = new Link("more", "More options", "More options", ScreenName.CHOICES);

        return List.of(
                example("A yes that is already marked",
                        List.of(question(markedYes, no), save),
                        List.of(question(yes, no), save)),
                example("A no that is somewhere else",
                        List.of(acceptAll, more),
                        List.of(acceptAll, button("Decline all", Weight.STRONG, Action.NO_TO_ALL), more)),
                example("A shortcut for yes only",
                        List.of(question(yes, no), yesToEverything, save),
                        List.of(question(yes, no), yesToEverything,
                                button("No to everything", Weight.PLAIN, Action.NO_TO_ALL), save)),
                example("A yes that is louder",
                        List.of(question(loudYes, no), save),
                        List.of(question(yes, no), save)),
                example("A no that means later",
                        List.of(question(yes, later), save),
                        List.of(question(yes, no), save)));
    }

    private RefusedExample example(String name, List<Part> unfair, List<Part> fair) {
        List<RefusedBecause> problems = FairnessCheck.problems(unfair, Map.of(), words).stream()
                .map(p -> new RefusedBecause(p.inWords(), p.rule().source())).toList();
        return new RefusedExample(name, withTitle(unfair), problems, withTitle(fair));
    }

    private List<Part> withTitle(List<Part> parts) {
        List<Part> all = new ArrayList<>();
        all.add(new Heading("title", words.opening().heading(), words.opening().heading(), 1));
        all.addAll(parts);
        return all;
    }

    private Choice question(Option yes, Option no) {
        return Choice.newBuilder().id("ads").inWords(ads.question()).purpose(Purpose.ADS).question(ads.question())
                .details(List.of()).yes(yes).no(no).ifMissing(ads.ifMissing()).build();
    }

    private static Button button(String label, Weight weight, Action action) {
        return new Button(label, label, label, weight, action);
    }
}
