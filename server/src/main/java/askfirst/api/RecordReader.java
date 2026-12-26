package askfirst.api;

import askfirst.people.Person;
import askfirst.record.AnswerRecord;
import askfirst.record.StoredAnswer;
import askfirst.record.Ticket;
import askfirst.screens.WordsLibrary;
import askfirst.types.RecordEntry;
import java.util.List;
import org.springframework.stereotype.Component;

/** The record as the person may read it: each answer with the question in the words they saw. */
@Component
public class RecordReader {

    private final AnswerRecord record;
    private final WordsLibrary words;

    public RecordReader(AnswerRecord record, WordsLibrary words) {
        this.record = record;
        this.words = words;
    }

    public List<RecordEntry> everythingAbout(Person person) {
        return record.all(person).stream().map(this::entry).toList();
    }

    private RecordEntry entry(StoredAnswer a) {
        RecordEntry.Builder entry = RecordEntry.newBuilder()
                .purpose(a.purpose())
                .answer(a.answer())
                .cameFrom(a.cameFrom())
                .region(a.region())
                .rule(a.rule())
                .client(a.client())
                .savedAt(a.savedAt().toInstant().toString());
        Ticket ticket = a.ticket();
        if (ticket != null) {
            entry.question(words.get(ticket.textVersion(), ticket.language()).questions().get(a.purpose()).question())
                    .textVersion(ticket.textVersion())
                    .language(ticket.language())
                    .testGroup(ticket.testGroup());
        }
        return entry.build();
    }
}
