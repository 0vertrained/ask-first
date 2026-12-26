package askfirst.record;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import askfirst.Browser;
import askfirst.DatabaseTest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The record can only be added to, and the same submission counts once. */
@DatabaseTest
class AnswerRecordTest {

    private static final Map<String, String> NO_TO_BOTH = Map.of("ADS", "NO", "MEASUREMENT", "NO");

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient db;

    @ParameterizedTest
    @ValueSource(strings = {
        "UPDATE answer SET answer = 'YES'",
        "DELETE FROM answer",
        "TRUNCATE answer",
        "DROP TABLE answer",
        "ALTER TABLE answer DROP CONSTRAINT answer_answer_check"
    })
    void theServersDatabaseUserCannotChangeOrDeleteAnAnswer(String sql) {
        assertThatThrownBy(() -> db.sql(sql).update())
                .hasStackTraceContaining(sql.startsWith("DROP") || sql.startsWith("ALTER")
                        ? "must be owner of table answer" : "permission denied for table answer");
    }

    @Test
    void aRepeatedSubmitChangesNothing() {
        Browser anna = new Browser(port, false);
        anna.signInAsNew("anna");
        UUID submission = UUID.randomUUID();

        assertThat(anna.save(submission, NO_TO_BOTH).at("/data/saveAnswers/added").asInt()).isEqualTo(2);
        assertThat(anna.save(submission, NO_TO_BOTH).at("/data/saveAnswers/added").asInt()).isZero();
        assertThat(anna.record()).hasSize(2);
    }

    @Test
    void theSameSubmitAtTheSameMomentCountsOnce() throws Exception {
        Browser anna = new Browser(port, false);
        anna.signInAsNew("anna");
        UUID submission = UUID.randomUUID();

        List<Integer> added = atOnce(20, () -> anna.save(submission, NO_TO_BOTH).at("/data/saveAnswers/added").asInt());

        assertThat(added.stream().mapToInt(Integer::intValue).sum()).isEqualTo(2);
        assertThat(anna.record()).hasSize(2);
    }

    @Test
    void aSubmissionCannotBeUsedAgainForAnotherAnswer() {
        Browser anna = new Browser(port, false);
        anna.signInAsNew("anna");
        UUID submission = UUID.randomUUID();
        anna.save(submission, NO_TO_BOTH);

        var answer = anna.save(submission, Map.of("ADS", "YES", "MEASUREMENT", "NO"));

        assertThat(answer.at("/errors/0/extensions/code").asString()).isEqualTo("SUBMISSION_REUSED");
        assertThat(anna.record()).hasSize(2);
        assertThat(anna.settings().get(0).get("on").asBoolean()).isFalse();
    }

    @Test
    void eitherAllAnswersOfAScreenAreStoredOrNone() {
        Browser carmen = new Browser(port, true);
        carmen.signInAsNew("carmen");
        int before = carmen.record().size();

        // Her browser says no to ads, so a yes to ads is refused, and the other answer goes with it.
        var answer = carmen.save(UUID.randomUUID(), Map.of("MEASUREMENT", "NO", "ADS", "YES"));

        assertThat(answer.at("/errors/0/extensions/code").asString()).isEqualTo("NOT_ALLOWED");
        assertThat(carmen.record()).hasSize(before);
    }

    @Test
    void theBrowsersSignalIsStoredOnceHoweverManyRequestsCarryIt() throws Exception {
        Browser carmen = new Browser(port, true);
        carmen.signInAsNew("carmen");

        atOnce(20, carmen::settings);

        assertThat(carmen.record()).singleElement().satisfies(entry -> {
            assertThat(entry.get("purpose").asString()).isEqualTo("ADS");
            assertThat(entry.get("answer").asString()).isEqualTo("NO");
            assertThat(entry.get("cameFrom").asString()).isEqualTo("BROWSER_SIGNAL");
        });
    }

    private static <T> List<T> atOnce(int times, Callable<T> task) throws Exception {
        try (ExecutorService threads = Executors.newFixedThreadPool(times)) {
            List<Future<T>> results = threads.invokeAll(IntStream.range(0, times).mapToObj(i -> task).toList());
            return results.stream().map(Future::resultNow).toList();
        }
    }
}
