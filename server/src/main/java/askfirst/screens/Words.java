package askfirst.screens;

import askfirst.types.Purpose;
import java.util.List;
import java.util.Map;

/**
 * Everything a screen can say, in one language and one version. The shape of a file in words/.
 *
 * @param no how a no has to begin, for the fairness check
 * @param putsOff words that put a question off instead of answering it, for the fairness check
 */
public record Words(
        List<String> no,
        List<String> putsOff,
        Opening opening,
        Choices choices,
        Footer footer,
        Child child,
        Details details,
        Buttons buttons,
        Map<Purpose, Question> questions,
        Facts facts) {

    public record Opening(String heading, String text, String askingAgain) {}

    public record Choices(String heading, String text, String offUntilYes, String onUntilNo, String browserSaidNo) {}

    public record Footer(String browserSaidNo) {}

    public record Child(String heading, String text) {}

    public record Details(String link) {}

    public record Buttons(String save, String back, String ifSavingFails, String ifNotTaken) {}

    public record Question(String question, String yes, String no, String ifMissing, List<String> whatChanges) {}

    public record Facts(String sentence, Map<String, String> rows) {}
}
