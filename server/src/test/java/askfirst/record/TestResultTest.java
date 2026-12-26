package askfirst.record;

import static org.assertj.core.api.Assertions.assertThat;

import askfirst.DatabaseTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/**
 * The view that answers the question of the test: who changed their mind within 30 days? The made-up
 * people here are rolled back at the end, because nothing can be deleted.
 */
@DatabaseTest
@Transactional
class TestResultTest {

    @Autowired
    JdbcClient db;

    private final String group = "a group of its own";

    @Test
    void itCountsPeopleAndOnlyThoseWhoHadTheTimeToChangeTheirMind() {
        String quick = somebody();
        answer(quick, "ADS", "YES", 1, 100);
        answer(quick, "ADS", "NO", 1, 97);
        answer(quick, "MEASUREMENT", "YES", 1, 100);
        answer(quick, "MEASUREMENT", "NO", 1, 97);
        String slow = somebody();
        answer(slow, "ADS", "YES", 1, 100);
        answer(slow, "ADS", "NO", 1, 60);
        String sure = somebody();
        answer(sure, "ADS", "NO", 1, 100);
        answer(sure, "ADS", "NO", 1, 95);
        String askedAgainWithNewWords = somebody();
        answer(askedAgainWithNewWords, "ADS", "YES", 1, 100);
        answer(askedAgainWithNewWords, "ADS", "NO", 2, 90);
        String tooEarlyToTell = somebody();
        answer(tooEarlyToTell, "ADS", "YES", 1, 5);
        answer(tooEarlyToTell, "ADS", "NO", 1, 4);
        String neverAnswered = somebody();
        shown(neverAnswered, 1, 50);

        Map<String, Object> result = db.sql("SELECT * FROM test_result WHERE test_group = :group")
                .param("group", group).query().singleRow();

        assertThat(result)
                .containsEntry("people_shown", 6L)
                .containsEntry("people_answered", 5L)
                .containsEntry("people_to_judge", 4L)
                .as("only the quick one, and only once").containsEntry("people_changed", 1L);
    }

    private String somebody() {
        String id = "result-" + UUID.randomUUID();
        db.sql("INSERT INTO person (id, name, home, region, kind, language) VALUES (:id, 'X', 'Y', 'EU', 'ADULT', 'en')")
                .param("id", id).update();
        return id;
    }

    private UUID shown(String person, int textVersion, int daysAgo) {
        return db.sql("""
                        INSERT INTO ticket (person_id, screen, purposes, text_version, language, test_group, shown_at)
                        VALUES (:person, 'CHOICES', '{ADS,MEASUREMENT}', :version, 'en', :group, now() - make_interval(days => :days))
                        RETURNING id
                        """)
                .param("person", person).param("version", textVersion).param("group", group).param("days", daysAgo)
                .query(UUID.class).single();
    }

    private void answer(String person, String purpose, String answer, int textVersion, int daysAgo) {
        db.sql("""
                        INSERT INTO answer (person_id, purpose, answer, came_from, ticket_id, region, rule, client, submission_id, saved_at)
                        VALUES (:person, :purpose, :answer, 'PERSON', :ticket, 'EU', 'ASK_FIRST', 'test 1.0', :submission,
                                now() - make_interval(days => :days))
                        """)
                .param("person", person).param("purpose", purpose).param("answer", answer)
                .param("ticket", shown(person, textVersion, daysAgo)).param("submission", UUID.randomUUID())
                .param("days", daysAgo).update();
    }
}
