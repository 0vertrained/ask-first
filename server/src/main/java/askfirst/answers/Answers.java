package askfirst.answers;

import askfirst.Refusal;
import askfirst.people.Person;
import askfirst.people.Visitor;
import askfirst.record.AnswerRecord;
import askfirst.record.StoredAnswer;
import askfirst.rules.Decision;
import askfirst.rules.Rule;
import askfirst.rules.RuleTable;
import askfirst.screens.TestGroup;
import askfirst.screens.WordsLibrary;
import askfirst.types.Answer;
import askfirst.types.AnswerInput;
import askfirst.types.Purpose;
import askfirst.types.SaveAnswersInput;
import askfirst.types.Source;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Checks answers before they are stored, and says what is on because of them. */
@Service
public class Answers {

    private final AnswerRecord record;
    private final RuleTable rules;
    private final WordsLibrary words;

    public Answers(AnswerRecord record, RuleTable rules, WordsLibrary words) {
        this.record = record;
        this.rules = rules;
        this.words = words;
    }

    /** What is on for this person, given their newest answers, and why. */
    public Map<Purpose, Decision> decisions(Person person, Map<Purpose, StoredAnswer> newest) {
        Map<Purpose, Decision> decisions = new EnumMap<>(Purpose.class);
        for (Purpose purpose : Purpose.values()) {
            StoredAnswer answer = newest.get(purpose);
            boolean wordsHaveChanged = answer != null && words.changedSince(answer.textVersion(), answer.language(), purpose);
            decisions.put(purpose, Decision.about(ruleFor(person, purpose), answer, wordsHaveChanged));
        }
        return decisions;
    }

    /**
     * Stores the answers of one screen, all of them or none.
     *
     * @return how many rows were added, 0 when this submission had arrived before
     */
    @Transactional
    public int save(Visitor visitor, SaveAnswersInput input) {
        UUID submission = submissionId(input);
        if (input.getClient().isBlank() || input.getClient().length() > 40) {
            throw new Refusal(Refusal.Code.MALFORMED, "The name of the client needs 1 to 40 characters");
        }
        if (!words.hasVersion(input.getTextVersion())) {
            throw new Refusal(Refusal.Code.UNKNOWN_WORDS, "There are no words with version " + input.getTextVersion());
        }
        int added = 0;
        for (AnswerInput answer : input.getAnswers()) {
            refuseIfNotAllowed(visitor, answer);
            StoredAnswer row = row(visitor.person(), answer.getPurpose(), answer.getAnswer(), Source.PERSON,
                    input.getTextVersion(), input.getClient());
            if (record.add(visitor.person(), submission, row)) {
                added++;
            } else if (!record.holds(visitor.person(), submission, answer.getPurpose(), answer.getAnswer())) {
                throw new Refusal(Refusal.Code.SUBMISSION_REUSED,
                        "This submission was already used for a different answer");
            }
        }
        return added;
    }

    private static UUID submissionId(SaveAnswersInput input) {
        try {
            return UUID.fromString(input.getSubmissionId());
        } catch (IllegalArgumentException e) {
            throw new Refusal(Refusal.Code.MALFORMED, "The submission id has to be a UUID");
        }
    }

    /** The question may not have been on the screen at all, so the rules are checked again here. */
    private void refuseIfNotAllowed(Visitor visitor, AnswerInput answer) {
        Rule rule = ruleFor(visitor.person(), answer.getPurpose());
        if (rule.mode() == Rule.Mode.NEVER) {
            throw new Refusal(Refusal.Code.NOT_ALLOWED, "This profile is never asked about " + answer.getPurpose());
        }
        boolean browserAlreadySaidNo = visitor.browserSaysNo() && rule.browserSignalIsANo();
        if (browserAlreadySaidNo && answer.getAnswer() == Answer.YES) {
            throw new Refusal(Refusal.Code.NOT_ALLOWED, "The browser says no to " + answer.getPurpose());
        }
    }

    /**
     * Global Privacy Control is a request in itself, so it is stored like a no from the person. That is
     * why it also counts on their TV, which doesn't send the signal. When the signal is gone, the no
     * stays: silence isn't a yes.
     */
    public void honorBrowserSignal(Person person) {
        List<StoredAnswer> all = record.all(person);
        Map<Purpose, StoredAnswer> newest = AnswerRecord.newestOf(all);
        for (Purpose purpose : Purpose.values()) {
            boolean alreadyNo = newest.containsKey(purpose) && newest.get(purpose).answer() == Answer.NO;
            if (ruleFor(person, purpose).browserSignalIsANo() && !alreadyNo) {
                // A browser sends many requests at once. They all work out the same id, so one row is added.
                String name = "browser signal/" + person.id() + "/" + all.size();
                UUID submission = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
                record.add(person, submission,
                        row(person, purpose, Answer.NO, Source.BROWSER_SIGNAL, words.newestVersion(), "Sec-GPC header"));
            }
        }
    }

    private StoredAnswer row(Person person, Purpose purpose, Answer answer, Source source, int version, String client) {
        return new StoredAnswer(purpose, answer, source, version, words.languageFor(person.language()),
                person.region(), TestGroup.of(person.id()), client, null);
    }

    private Rule ruleFor(Person person, Purpose purpose) {
        return rules.ruleFor(person.region(), person.kind(), purpose);
    }
}
