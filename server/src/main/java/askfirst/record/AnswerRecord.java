package askfirst.record;

import askfirst.people.Person;
import askfirst.types.Answer;
import askfirst.types.Purpose;
import askfirst.types.Region;
import askfirst.types.Source;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * The record of all answers. This class can add and read, and so can its database user. There is
 * no update and no delete: taking an answer back is a new row.
 */
@Repository
public class AnswerRecord {

    private final JdbcClient db;

    public AnswerRecord(JdbcClient db) {
        this.db = db;
    }

    /**
     * Adds one answer. The database keeps one row for each submission and purpose, so when the same
     * submission arrives again, also at the same moment, the second one adds nothing.
     *
     * @return whether a row was added
     */
    public boolean add(Person person, UUID submission, StoredAnswer a) {
        int rows = db.sql("""
                        INSERT INTO answer (person_id, purpose, answer, came_from, text_version, language,
                                            region, test_group, client, submission_id)
                        VALUES (:person, :purpose, :answer, :cameFrom, :textVersion, :language,
                                :region, :testGroup, :client, :submission)
                        ON CONFLICT (submission_id, purpose) DO NOTHING
                        """)
                .param("person", person.id())
                .param("purpose", a.purpose().name())
                .param("answer", a.answer().name())
                .param("cameFrom", a.cameFrom().name())
                .param("textVersion", a.textVersion())
                .param("language", a.language())
                .param("region", a.region().name())
                .param("testGroup", a.testGroup())
                .param("client", a.client())
                .param("submission", submission)
                .update();
        return rows == 1;
    }

    /** Whether this submission is already stored for this person with exactly this answer. */
    public boolean holds(Person person, UUID submission, Purpose purpose, Answer answer) {
        return db.sql("""
                        SELECT count(*) FROM answer
                        WHERE submission_id = :submission AND purpose = :purpose
                          AND person_id = :person AND answer = :answer
                        """)
                .param("submission", submission)
                .param("purpose", purpose.name())
                .param("person", person.id())
                .param("answer", answer.name())
                .query(Long.class)
                .single() == 1;
    }

    /** The newest answer for each purpose. Purposes without one are not in the map. */
    public Map<Purpose, StoredAnswer> newest(Person person) {
        return newestOf(all(person));
    }

    public static Map<Purpose, StoredAnswer> newestOf(List<StoredAnswer> newestFirst) {
        Map<Purpose, StoredAnswer> newest = new EnumMap<>(Purpose.class);
        newestFirst.forEach(a -> newest.putIfAbsent(a.purpose(), a));
        return newest;
    }

    /** The versions of the words that anybody has ever answered to. */
    public List<Integer> versionsAnswered() {
        return db.sql("SELECT DISTINCT text_version FROM answer").query(Integer.class).list();
    }

    /** Every answer, newest first. */
    public List<StoredAnswer> all(Person person) {
        return db.sql("""
                        SELECT purpose, answer, came_from, text_version, language, region, test_group, client, saved_at
                        FROM answer WHERE person_id = :person ORDER BY id DESC
                        """)
                .param("person", person.id())
                .query((row, n) -> new StoredAnswer(
                        Purpose.valueOf(row.getString("purpose")),
                        Answer.valueOf(row.getString("answer")),
                        Source.valueOf(row.getString("came_from")),
                        row.getInt("text_version"),
                        row.getString("language"),
                        Region.valueOf(row.getString("region")),
                        row.getString("test_group"),
                        row.getString("client"),
                        row.getObject("saved_at", OffsetDateTime.class)))
                .list();
    }
}
