package askfirst.fairness;

import askfirst.Refusal;
import askfirst.record.StoredAnswer;
import askfirst.screens.Words;
import askfirst.types.Action;
import askfirst.types.Answer;
import askfirst.types.Button;
import askfirst.types.Choice;
import askfirst.types.FairnessRule;
import askfirst.types.Option;
import askfirst.types.Presses;
import askfirst.types.Problem;
import askfirst.types.Purpose;
import askfirst.types.Screen;
import askfirst.types.Weight;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

    private FairnessCheck() {}

    public static void refuseIfUnfair(Screen screen, Map<Purpose, StoredAnswer> newest, Words words) {
        List<Problem> problems = problems(screen, newest, words);
        if (!problems.isEmpty()) {
            throw new Refusal(Refusal.Code.UNFAIR_SCREEN, problems.stream()
                    .map(p -> p.getRule() + ": " + p.getInWords())
                    .collect(Collectors.joining(" ")));
        }
    }

    /** @param newest the answers on record. Only those may be marked on the screen. */
    public static List<Problem> problems(Screen screen, Map<Purpose, StoredAnswer> newest, Words words) {
        List<Problem> problems = new ArrayList<>();
        for (Choice choice : choices(screen)) {
            checkOneQuestion(choice, newest.get(choice.getPurpose()), words, problems);
        }
        checkButtons(screen, problems);

        Integer yes = presses(screen, Answer.YES);
        Integer no = presses(screen, Answer.NO);
        if (yes != null && no == null && problems.stream().noneMatch(FairnessCheck::isMissingNo)) {
            problems.add(problem(FairnessRule.NO_IS_MISSING, "There is a way to say yes here and none to say no."));
        }
        if (yes != null && no != null && no > yes) {
            problems.add(problem(FairnessRule.NO_TAKES_MORE_PRESSES,
                    "A yes takes " + yes + (yes == 1 ? " press" : " presses") + " and a no takes " + no + "."));
        }
        return problems;
    }

    private static void checkOneQuestion(Choice choice, StoredAnswer onRecord, Words words, List<Problem> problems) {
        Option yes = option(choice, Answer.YES);
        Option no = option(choice, Answer.NO);

        for (Option option : choice.getOptions()) {
            boolean theirOwn = onRecord != null && onRecord.answer() == option.getAnswer();
            if (option.getPicked() && !theirOwn) {
                problems.add(problem(FairnessRule.ANSWER_PICKED_IN_ADVANCE,
                        "“" + option.getLabel() + "” is marked, but the person never picked it."));
            }
        }
        if (yes != null && no == null) {
            problems.add(problem(FairnessRule.NO_IS_MISSING, "The question has a yes and no way to say no."));
        }
        if (yes != null && no != null && standsOut(yes.getWeight(), no.getWeight())) {
            problems.add(problem(FairnessRule.NO_LOOKS_WEAKER, "The yes stands out more than the no."));
        }
        if (no != null && !startsWith(no.getLabel(), words.no())) {
            problems.add(problem(FairnessRule.NO_IS_NOT_A_NO,
                    "“" + no.getLabel() + "” puts the question off. It doesn't say no."));
        }
    }

    private static void checkButtons(Screen screen, List<Problem> problems) {
        Button yesToAll = button(screen, Action.YES_TO_ALL);
        Button noToAll = button(screen, Action.NO_TO_ALL);
        if (yesToAll != null && noToAll != null && standsOut(yesToAll.getWeight(), noToAll.getWeight())) {
            problems.add(problem(FairnessRule.NO_LOOKS_WEAKER, "The yes stands out more than the no."));
        }
    }

    private static boolean standsOut(Weight yes, Weight no) {
        return yes == Weight.STRONG && no == Weight.PLAIN;
    }

    /** How many presses each answer takes, for clients that want to show it. Null when the screen asks nothing. */
    public static Presses presses(Screen screen) {
        Integer yes = presses(screen, Answer.YES);
        Integer no = presses(screen, Answer.NO);
        return yes == null && no == null ? null : new Presses(yes, no);
    }

    /**
     * The shortest way to give one answer to everything: one press on a button that does it all, or one
     * press for each question and one to save. Marked answers don't shorten it, because the count
     * should say how hard the screen is and not what somebody answered last time.
     *
     * @return null if this screen has no way to give that answer
     */
    private static Integer presses(Screen screen, Answer answer) {
        if (button(screen, answer == Answer.YES ? Action.YES_TO_ALL : Action.NO_TO_ALL) != null) {
            return 1;
        }
        List<Choice> choices = choices(screen);
        boolean everyQuestionHasIt = choices.stream().allMatch(c -> option(c, answer) != null);
        boolean canSave = button(screen, Action.SAVE) != null;
        return !choices.isEmpty() && everyQuestionHasIt && canSave ? choices.size() + 1 : null;
    }

    private static boolean startsWith(String label, String word) {
        return label.equals(word) || label.startsWith(word + " ") || label.startsWith(word + ",");
    }

    private static List<Choice> choices(Screen screen) {
        return screen.getParts().stream().filter(Choice.class::isInstance).map(Choice.class::cast).toList();
    }

    private static Button button(Screen screen, Action action) {
        return screen.getParts().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.getAction() == action).findFirst().orElse(null);
    }

    private static Option option(Choice choice, Answer answer) {
        return choice.getOptions().stream().filter(o -> o.getAnswer() == answer).findFirst().orElse(null);
    }

    private static boolean isMissingNo(Problem problem) {
        return problem.getRule() == FairnessRule.NO_IS_MISSING;
    }

    private static Problem problem(FairnessRule rule, String inWords) {
        return Problem.newBuilder().rule(rule).inWords(inWords).source(source(rule)).build();
    }

    /** Where each rule comes from. "CCPA regulations" are title 11, division 6 of the California Code of Regulations. */
    private static String source(FairnessRule rule) {
        return switch (rule) {
            case ANSWER_PICKED_IN_ADVANCE -> "GDPR recital 32, EDPB cookie banner report point 10";
            case NO_IS_MISSING -> "CCPA regulations 7004(a)(2)(B) and (C), EDPB cookie banner report point 8";
            case NO_TAKES_MORE_PRESSES -> "CCPA regulations 7004(a)(2)(A) and (C)";
            case NO_LOOKS_WEAKER -> "CCPA regulations 7004(a)(2)(D)";
            case NO_IS_NOT_A_NO -> "CCPA regulations 7004(a)(2)(B)";
        };
    }
}
