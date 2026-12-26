package askfirst.record;

import static org.assertj.core.api.Assertions.assertThat;

import askfirst.DatabaseTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The view that answers the question of the test: who changed their mind within 30 days? */
@DatabaseTest
class TestResultTest {

    @Autowired
    JdbcClient db;

    /** Nothing can be deleted afterwards, so each run uses a group name of its own. */
    private final String group = "test-" + UUID.randomUUID();

    @Test
    void itCountsPeopleWhoChangedTheirMindInTime() {
        String quick = somebody();
        answer(quick, "YES", 0);
        answer(quick, "NO", 3);
        String slow = somebody();
        answer(slow, "YES", 0);
        answer(slow, "NO", 40);
        String sure = somebody();
        answer(sure, "NO", 0);
        answer(sure, "NO", 5);
        String silent = somebody();
        answer(silent, "NO", 0);

        Map<String, Object> result = db.sql("SELECT answers, changed_within_30_days FROM test_result WHERE test_group = :group")
                .param("group", group).query().singleRow();

        assertThat(result).containsEntry("answers", 4L).containsEntry("changed_within_30_days", 1L);
    }

    private String somebody() {
        String id = "result-" + UUID.randomUUID();
        db.sql("INSERT INTO person (id, name, home, region, kind, language) VALUES (:id, 'X', 'Y', 'EU', 'ADULT', 'en')")
                .param("id", id).update();
        return id;
    }

    private void answer(String person, String answer, int day) {
        db.sql("""
                        INSERT INTO answer (person_id, purpose, answer, came_from, text_version, language, region,
                                            test_group, client, submission_id, saved_at)
                        VALUES (:person, 'ADS', :answer, 'PERSON', 1, 'en', 'EU', :group, 'test 1.0', :submission,
                                timestamptz '2026-01-01' + make_interval(days => :day))
                        """)
                .param("person", person).param("answer", answer).param("group", group)
                .param("submission", UUID.randomUUID()).param("day", day).update();
    }
}
