package askfirst.fairness;

import askfirst.Refusal;
import askfirst.screens.Words;
import askfirst.types.Action;
import askfirst.types.Answer;
import askfirst.types.Button;
import askfirst.types.Choice;
import askfirst.types.Facts;
import askfirst.types.Heading;
import askfirst.types.Link;
import askfirst.types.Option;
import askfirst.types.Part;
import askfirst.types.Purpose;
import askfirst.types.Text;
import askfirst.types.Weight;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Refuses a screen on which "no" is harder than "yes". Every screen passes here before it leaves
 * the server, and a test sends every screen there can be through it, so an unfair one can't be built
 * into a release either.
 *
 * <p>It sees what a screen means, not how it looks. That yes and no are drawn at the same size and in
 * the same colors is measured in a real browser, see e2e/tests/same-weight.spec.ts.
 */
public final class FairnessCheck {

    /** The kinds of parts this check has an opinion about. See {@link #refuseUnknownParts}. */
    private static final Set<Class<? extends Part>> KNOWN =
            Set.of(Heading.class, Text.class, Choice.class, Button.class, Link.class, Facts.class);

    private FairnessCheck() {}

    /** @param theirAnswers the answers this person gave that still count. No other may be marked. */
    public static void refuseIfUnfair(List<Part> parts, Map<Purpose, Answer> theirAnswers, Words words) {
        List<Problem> problems = problems(parts, theirAnswers, words);
        if (!problems.isEmpty()) {
            throw new Refusal(Refusal.Code.UNFAIR_SCREEN,
                    problems.stream().map(p -> p.rule() + ": " + p.inWords()).collect(Collectors.joining(" ")));
        }
    }

    public static List<Problem> problems(List<Part> parts, Map<Purpose, Answer> theirAnswers, Words words) {
        refuseUnknownParts(parts);
        List<Problem> problems = new ArrayList<>();
        for (Choice choice : choices(parts)) {
            checkMarks(choice, theirAnswers.get(choice.getPurpose()), problems);
            checkWeights(choice.getYes().getWeight(), choice.getNo().getWeight(), problems);
            checkSaysNo(choice.getNo().getLabel(), words, problems);
        }

        Button yesToAll = button(parts, Action.YES_TO_ALL);
        Button noToAll = button(parts, Action.NO_TO_ALL);
        if (yesToAll != null && noToAll != null) {
            checkWeights(yesToAll.getWeight(), noToAll.getWeight(), problems);
        }
        if (noToAll != null) {
            checkSaysNo(noToAll.getLabel(), words, problems);
        }
        checkPresses(parts, problems);
        return problems;
    }

    private static void checkMarks(Choice choice, Answer theirAnswer, List<Problem> problems) {
        if (choice.getYes().getPicked() && theirAnswer != Answer.YES) {
            problems.add(markedInAdvance(choice.getYes()));
        }
        if (choice.getNo().getPicked() && theirAnswer != Answer.NO) {
            problems.add(markedInAdvance(choice.getNo()));
        }
    }

    private static Problem markedInAdvance(Option option) {
        return new Problem(FairnessRule.ANSWER_PICKED_IN_ADVANCE,
                "“" + option.getLabel() + "” is marked, but the person never picked it.");
    }

    private static void checkWeights(Weight yes, Weight no, List<Problem> problems) {
        if (yes == Weight.STRONG && no == Weight.PLAIN) {
            problems.add(new Problem(FairnessRule.NO_LOOKS_WEAKER, "The yes stands out more than the no."));
        }
    }

    /** A no begins with a word for no, and doesn't take it back by putting the question off. */
    private static void checkSaysNo(String label, Words words, List<Problem> problems) {
        boolean beginsWithNo = words.no().stream().anyMatch(no -> label.matches("(?i)" + no + "\\b.*"));
        boolean putsOff = words.putsOff().stream().anyMatch(later -> label.toLowerCase().contains(later));
        if (!beginsWithNo || putsOff) {
            problems.add(new Problem(FairnessRule.NO_IS_NOT_A_NO, "“" + label + "” isn't a clear no."));
        }
    }

    private static void checkPresses(List<Part> parts, List<Problem> problems) {
        Integer yes = presses(parts, Answer.YES);
        Integer no = presses(parts, Answer.NO);
        if (yes != null && no == null) {
            problems.add(new Problem(FairnessRule.NO_IS_MISSING, "There is a way to say yes here and none to say no."));
        }
        if (yes != null && no != null && no > yes) {
            problems.add(new Problem(FairnessRule.NO_TAKES_MORE_PRESSES,
                    "A yes takes " + yes + (yes == 1 ? " press" : " presses") + " and a no takes " + no + "."));
        }
    }

    /**
     * The shortest way to give one answer to everything: one press on a button that does it all, or one
     * press for each question and one to save. Marked answers don't shorten it, because the count
     * should say how hard the screen is and not what somebody answered last time.
     *
     * @return null if this screen has no way to give that answer
     */
    public static Integer presses(List<Part> parts, Answer answer) {
        if (button(parts, answer == Answer.YES ? Action.YES_TO_ALL : Action.NO_TO_ALL) != null) {
            return 1;
        }
        int questions = choices(parts).size();
        return questions > 0 && button(parts, Action.SAVE) != null ? questions + 1 : null;
    }

    /**
     * Somebody who adds a new kind of part has to come here and think about how it could be unfair.
     * Until then no screen with it is sent.
     */
    private static void refuseUnknownParts(List<Part> parts) {
        for (Part part : parts) {
            if (!KNOWN.contains(part.getClass())) {
                throw new IllegalStateException("FairnessCheck doesn't know the part " + part.getClass().getSimpleName()
                        + ". Decide there how it could be unfair, and then add it to KNOWN.");
            }
        }
    }

    private static List<Choice> choices(List<Part> parts) {
        return parts.stream().filter(Choice.class::isInstance).map(Choice.class::cast).toList();
    }

    private static Button button(List<Part> parts, Action action) {
        return parts.stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.getAction() == action).findFirst().orElse(null);
    }
}
