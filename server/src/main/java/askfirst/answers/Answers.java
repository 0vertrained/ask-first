package askfirst.answers;

import askfirst.Refusal;
import askfirst.people.Person;
import askfirst.people.Visitor;
import askfirst.record.AnswerRecord;
import askfirst.record.StoredAnswer;
import askfirst.record.Ticket;
import askfirst.record.Tickets;
import askfirst.rules.Decision;
import askfirst.rules.Rule;
import askfirst.rules.RuleTable;
import askfirst.screens.WordsLibrary;
import askfirst.types.Answer;
import askfirst.types.AnswerInput;
import askfirst.types.Purpose;
import askfirst.types.RuleMode;
import askfirst.types.SaveAnswersInput;
import askfirst.types.Source;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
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
    private final Tickets tickets;
    private final RuleTable rules;
    private final WordsLibrary words;

    public Answers(AnswerRecord record, Tickets tickets, RuleTable rules, WordsLibrary words) {
        this.record = record;
        this.tickets = tickets;
        this.rules = rules;
        this.words = words;
    }

    /** What is on for this person, given their newest answers, and why. */
    public Map<Purpose, Decision> decisions(Person person, Map<Purpose, StoredAnswer> newest) {
        Map<Purpose, Decision> decisions = new EnumMap<>(Purpose.class);
        for (Purpose purpose : Purpose.values()) {
            StoredAnswer answer = newest.get(purpose);
            Ticket ticket = answer == null ? null : answer.ticket();
            decisions.put(purpose, Decision.about(ruleFor(person, purpose), answer, ticket != null && isOutdated(ticket, purpose)));
        }
        return decisions;
    }

    /**
     * @param added how many rows are new, 0 when this submission had arrived before
     * @param yesNotTaken where a yes no longer fits what holds today
     */
    public record Saved(int added, List<Purpose> yesNotTaken) {}

    /**
     * Stores the answers to one screen. A no is always taken, from any screen, however old, and also when
     * a yes next to it can't be.
     */
    @Transactional
    public Saved save(Visitor visitor, SaveAnswersInput input) {
        refuseIfMalformed(input);
        Person person = visitor.person();
        UUID submission = uuid(input.getSubmissionId());
        Ticket ticket = tickets.find(person, uuid(input.getTicket())).orElseThrow(
                () -> new Refusal(Refusal.Code.NOT_ALLOWED, "This person was never shown such a screen"));
        input.getAnswers().forEach(answer -> refuseIfNotAsked(person, ticket, answer.getPurpose()));

        int added = 0;
        List<Purpose> yesNotTaken = new ArrayList<>();
        for (AnswerInput answer : input.getAnswers()) {
            if (answer.getAnswer() == Answer.YES && !yesStillFits(visitor, ticket, answer.getPurpose())) {
                yesNotTaken.add(answer.getPurpose());
                continue;
            }
            StoredAnswer row = new StoredAnswer(answer.getPurpose(), answer.getAnswer(), Source.PERSON, ticket,
                    person.region(), ruleFor(person, answer.getPurpose()).mode(), input.getClient(), null);
            if (record.add(person, submission, row)) {
                added++;
            } else if (!record.holds(person, submission, answer.getPurpose(), answer.getAnswer())) {
                throw new Refusal(Refusal.Code.SUBMISSION_REUSED,
                        "This submission was already used for a different answer");
            }
        }
        return new Saved(added, yesNotTaken);
    }

    private static void refuseIfMalformed(SaveAnswersInput input) {
        if (input.getClient().isBlank() || input.getClient().length() > 40) {
            throw new Refusal(Refusal.Code.MALFORMED, "The name of the client needs 1 to 40 characters");
        }
        List<Purpose> purposes = input.getAnswers().stream().map(AnswerInput::getPurpose).toList();
        if (purposes.isEmpty() || purposes.stream().distinct().count() < purposes.size()) {
            throw new Refusal(Refusal.Code.MALFORMED, "A submission needs one answer for each question, and at least one");
        }
    }

    private void refuseIfNotAsked(Person person, Ticket ticket, Purpose purpose) {
        if (!ticket.purposes().contains(purpose) || ruleFor(person, purpose).mode() == RuleMode.NEVER) {
            throw new Refusal(Refusal.Code.NOT_ALLOWED, "This person wasn't asked about " + purpose);
        }
    }

    /** A yes has to be a yes to the words of today, and it can't outvote the browser while that says no. */
    private boolean yesStillFits(Visitor visitor, Ticket ticket, Purpose purpose) {
        boolean browserSaysNo = visitor.browserSaysNo() && ruleFor(visitor.person(), purpose).browserSignalIsANo();
        return !browserSaysNo && !isOutdated(ticket, purpose);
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
            Rule rule = ruleFor(person, purpose);
            boolean alreadyNo = newest.containsKey(purpose) && newest.get(purpose).answer() == Answer.NO;
            if (rule.browserSignalIsANo() && !alreadyNo) {
                // A browser sends many requests at once. They all work out the same id, so one row is added.
                UUID submission = UUID.nameUUIDFromBytes(("browser signal " + all.size()).getBytes(StandardCharsets.UTF_8));
                record.add(person, submission, new StoredAnswer(purpose, Answer.NO, Source.BROWSER_SIGNAL, null,
                        person.region(), rule.mode(), "Sec-GPC header", null));
            }
        }
    }

    private boolean isOutdated(Ticket ticket, Purpose purpose) {
        return words.changedSince(ticket.textVersion(), ticket.language(), purpose);
    }

    private Rule ruleFor(Person person, Purpose purpose) {
        return rules.ruleFor(person.region(), person.kind(), purpose);
    }

    private static UUID uuid(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw new Refusal(Refusal.Code.MALFORMED, "Tickets and submission ids are UUIDs");
        }
    }
}
