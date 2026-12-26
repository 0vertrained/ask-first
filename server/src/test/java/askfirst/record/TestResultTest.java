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
    void everybodyGetsTheSame30Days() {
        String quick = asked(100);
        answer(quick, "ADS", "YES", 1, 100);
        answer(quick, "ADS", "NO", 1, 97);
        answer(quick, "MEASUREMENT", "YES", 1, 100);
        answer(quick, "MEASUREMENT", "NO", 1, 97);
        String tooSlow = asked(100);
        answer(tooSlow, "ADS", "YES", 1, 100);
        answer(tooSlow, "ADS", "NO", 1, 60);
        String sure = asked(100);
        answer(sure, "ADS", "NO", 1, 100);
        answer(sure, "ADS", "NO", 1, 95);
        String askedAgainWithNewWords = asked(100);
        answer(askedAgainWithNewWords, "ADS", "YES", 1, 100);
        answer(askedAgainWithNewWords, "ADS", "NO", 2, 90);
        String leftWithoutAnAnswer = asked(50);
        String tooEarlyToTell = asked(5);
        answer(tooEarlyToTell, "ADS", "YES", 1, 5);
        answer(tooEarlyToTell, "ADS", "NO", 1, 4);
        String onlyLookedAtTheChoices = somebody();
        shown(onlyLookedAtTheChoices, "CHOICES", 1, 50);

        Map<String, Object> result = db.sql("SELECT * FROM test_result WHERE test_group = :group")
                .param("group", group).query().singleRow();

        assertThat(result)
                .containsEntry("people_asked", 5L)
                .containsEntry("people_answered", 4L)
                .as("only the quick one, and only once").containsEntry("people_who_changed", 1L);
    }

    private String asked(int daysAgo) {
        String person = somebody();
        shown(person, "OPENING", 1, daysAgo);
        return person;
    }

    private String somebody() {
        String id = "result-" + UUID.randomUUID();
        db.sql("INSERT INTO person (id, name, home, region, kind, language) VALUES (:id, 'X', 'Y', 'EU', 'ADULT', 'en')")
                .param("id", id).update();
        return id;
    }

    /** Like the server, this gives the same ticket for the same screen. */
    private UUID shown(String person, String screen, int textVersion, int daysAgo) {
        db.sql("""
                        INSERT INTO ticket (person_id, screen, purposes, text_version, language, test, test_group, shown_at)
                        VALUES (:person, :screen, '{ADS,MEASUREMENT}', :version, 'en', 'some test', :group, now() - make_interval(days => :days))
                        ON CONFLICT DO NOTHING
                        """)
                .param("person", person).param("screen", screen).param("version", textVersion).param("group", group)
                .param("days", daysAgo).update();
        return db.sql("SELECT id FROM ticket WHERE person_id = :person AND screen = :screen AND text_version = :version")
                .param("person", person).param("screen", screen).param("version", textVersion).query(UUID.class).single();
    }

    private void answer(String person, String purpose, String answer, int textVersion, int daysAgo) {
        db.sql("""
                        INSERT INTO answer (person_id, purpose, answer, came_from, ticket_id, region, rule, client, submission_id, saved_at)
                        VALUES (:person, :purpose, :answer, 'PERSON', :ticket, 'EU', 'ASK_FIRST', 'test 1.0', :submission,
                                now() - make_interval(days => :days))
                        """)
                .param("person", person).param("purpose", purpose).param("answer", answer)
                .param("ticket", shown(person, "OPENING", textVersion, daysAgo)).param("submission", UUID.randomUUID())
                .param("days", daysAgo).update();
    }
}
