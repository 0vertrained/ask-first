package askfirst.api;

import askfirst.people.Person;
import askfirst.record.AnswerRecord;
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
        return record.all(person).stream().map(a -> RecordEntry.newBuilder()
                .purpose(a.purpose())
                .answer(a.answer())
                .cameFrom(a.cameFrom())
                .question(words.get(a.textVersion(), a.language()).questions().get(a.purpose()).question())
                .textVersion(a.textVersion())
                .language(a.language())
                .region(a.region())
                .testGroup(a.testGroup())
                .client(a.client())
                .savedAt(a.savedAt().toInstant().toString())
                .build()).toList();
    }
}
