package askfirst.demo;

import askfirst.fairness.FairnessCheck;
import askfirst.screens.Words;
import askfirst.screens.WordsLibrary;
import askfirst.types.Action;
import askfirst.types.Answer;
import askfirst.types.Button;
import askfirst.types.Choice;
import askfirst.types.Heading;
import askfirst.types.Link;
import askfirst.types.Option;
import askfirst.types.Part;
import askfirst.types.Purpose;
import askfirst.types.RefusedExample;
import askfirst.types.Screen;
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
    private final int version;

    public UnfairExamples(WordsLibrary library) {
        this.version = library.newestVersion();
        this.words = library.get(version, "en");
        this.ads = words.questions().get(Purpose.ADS);
    }

    public List<RefusedExample> all() {
        Option yes = new Option(Answer.YES, ads.yes(), Weight.PLAIN, false);
        Option no = new Option(Answer.NO, ads.no(), Weight.PLAIN, false);
        Option markedYes = new Option(Answer.YES, ads.yes(), Weight.PLAIN, true);
        Option loudYes = new Option(Answer.YES, ads.yes(), Weight.STRONG, false);
        Option later = new Option(Answer.NO, "Maybe later", Weight.PLAIN, false);
        Button save = button(words.buttons().save(), Weight.PLAIN, Action.SAVE);
        Link more = new Link("more", "More options", "More options", ScreenName.CHOICES);

        return List.of(
                example("A yes that is already marked",
                        List.of(question(markedYes, no), save),
                        List.of(question(yes, no), save)),
                example("A no that is somewhere else",
                        List.of(button("Accept all", Weight.STRONG, Action.YES_TO_ALL), more),
                        List.of(button("Accept all", Weight.STRONG, Action.YES_TO_ALL),
                                button("Decline all", Weight.STRONG, Action.NO_TO_ALL), more)),
                example("A shortcut for yes only",
                        List.of(question(yes, no), button("Yes to everything", Weight.PLAIN, Action.YES_TO_ALL), save),
                        List.of(question(yes, no), button("Yes to everything", Weight.PLAIN, Action.YES_TO_ALL),
                                button("No to everything", Weight.PLAIN, Action.NO_TO_ALL), save)),
                example("A yes that is louder",
                        List.of(question(loudYes, no), save),
                        List.of(question(yes, no), save)),
                example("A no that means later",
                        List.of(question(yes, later), save),
                        List.of(question(yes, no), save)));
    }

    private RefusedExample example(String name, List<Part> unfair, List<Part> fair) {
        Screen screen = screen(unfair);
        return RefusedExample.newBuilder().name(name).screen(screen).fixed(screen(fair))
                .problems(FairnessCheck.problems(screen, Map.of(), words)).build();
    }

    private Screen screen(List<Part> parts) {
        List<Part> all = new ArrayList<>();
        all.add(new Heading("title", words.opening().heading(), words.opening().heading(), 1));
        all.addAll(parts);
        return Screen.newBuilder().name(ScreenName.OPENING).textVersion(version).language("en").testGroup("A")
                .parts(all).ifSavingFails(words.buttons().ifSavingFails()).build();
    }

    private Choice question(Option... options) {
        return Choice.newBuilder().id("ads").inWords(ads.question()).purpose(Purpose.ADS).question(ads.question())
                .details(List.of()).options(List.of(options)).ifMissing(ads.ifMissing()).build();
    }

    private static Button button(String label, Weight weight, Action action) {
        return new Button(label, label, label, weight, action);
    }
}
