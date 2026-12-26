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
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The record can only be added to, the same submission counts once, and nobody can touch somebody else's. */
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
        "UPDATE ticket SET text_version = 1",
        "DELETE FROM ticket"
    })
    void theServersDatabaseUserCannotChangeOrDeleteWhatIsOnRecord(String sql) {
        assertThatThrownBy(() -> db.sql(sql).update()).hasStackTraceContaining("permission denied for table");
    }

    @Test
    void norTearItDownOrGiveItselfMoreRights() {
        assertThatThrownBy(() -> db.sql("DROP TABLE answer").update()).hasStackTraceContaining("must be owner of table answer");
        assertThatThrownBy(() -> db.sql("ALTER TABLE answer DROP CONSTRAINT answer_answer_check").update())
                .hasStackTraceContaining("must be owner of table answer");
        // PostgreSQL only warns here and grants nothing.
        db.sql("GRANT UPDATE ON answer TO ask_first_app").update();
        assertThatThrownBy(() -> db.sql("UPDATE answer SET answer = 'YES'").update())
                .hasStackTraceContaining("permission denied for table answer");
    }

    @Test
    void aRepeatedSubmitChangesNothing() {
        Browser owen = signedIn("owen", false);
        String ticket = owen.ticketFor("OPENING");
        UUID submission = UUID.randomUUID();

        assertThat(added(owen.save(ticket, submission, NO_TO_BOTH))).isEqualTo(2);
        assertThat(added(owen.save(ticket, submission, NO_TO_BOTH))).isZero();
        assertThat(owen.record()).hasSize(2);
    }

    @Test
    void theSameSubmitAtTheSameMomentCountsOnce() throws Exception {
        Browser owen = signedIn("owen", false);
        String ticket = owen.ticketFor("OPENING");
        UUID submission = UUID.randomUUID();

        List<Integer> added = atOnce(20, () -> added(owen.save(ticket, submission, NO_TO_BOTH)));

        assertThat(added.stream().mapToInt(Integer::intValue).sum()).isEqualTo(2);
        assertThat(owen.record()).hasSize(2);
    }

    @Test
    void aSubmissionCannotBeUsedAgainForAnotherAnswer() {
        Browser owen = signedIn("owen", false);
        String ticket = owen.ticketFor("OPENING");
        UUID submission = UUID.randomUUID();
        owen.save(ticket, submission, NO_TO_BOTH);

        var answer = owen.save(ticket, submission, Map.of("ADS", "YES", "MEASUREMENT", "NO"));

        assertThat(answer.at("/errors/0/extensions/code").asString()).isEqualTo("SUBMISSION_REUSED");
        assertThat(owen.record()).hasSize(2);
        assertThat(owen.settings().get(0).get("on").asBoolean()).isFalse();
    }

    @Test
    void aNoIsStoredEvenIfTheYesNextToItIsNotTaken() {
        Browser carmen = signedIn("carmen", false);
        String ticket = carmen.ticketFor("CHOICES");
        Browser withSignal = new Browser(port, true);
        withSignal.signInAs(carmen.id());
        withSignal.settings();

        // Her browser says no to ads by now.
        var answer = withSignal.save(ticket, UUID.randomUUID(), Map.of("MEASUREMENT", "NO", "ADS", "YES"));

        assertThat(answer.at("/data/saveAnswers/yesNotTaken/0").asString()).isEqualTo("ADS");
        assertThat(carmen.settings()).allSatisfy(setting -> assertThat(setting.get("on").asBoolean()).isFalse());
    }

    @Test
    void showingTheSameScreenAgainAddsNothing() {
        Browser owen = signedIn("owen", false);
        String ticket = owen.ticketFor("OPENING");
        String fiftyTimes = IntStream.range(0, 50).mapToObj(i -> "t" + i + ": ticket").collect(Collectors.joining(" "));

        var answer = owen.ask("{ screen(name: OPENING) { " + fiftyTimes + " } }", Map.of());

        assertThat(answer.at("/data/screen/t49").asString()).isEqualTo(ticket);
        assertThat(db.sql("SELECT count(*) FROM ticket WHERE person_id = :id").param("id", owen.id()).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void theBrowsersSignalIsStoredOnceHoweverManyRequestsCarryIt() throws Exception {
        Browser carmen = signedIn("carmen", true);

        atOnce(20, carmen::settings);

        assertThat(carmen.record()).singleElement().satisfies(entry -> {
            assertThat(entry.get("purpose").asString()).isEqualTo("ADS");
            assertThat(entry.get("answer").asString()).isEqualTo("NO");
            assertThat(entry.get("cameFrom").asString()).isEqualTo("BROWSER_SIGNAL");
            assertThat(entry.get("question").isNull()).as("nobody was asked").isTrue();
        });
    }

    /** The id for the browser's signal can be guessed. That must not help anybody. */
    @Test
    void nobodyCanUseUpAnIdThatSomebodyElseNeeds() {
        Browser carmen = signedIn("carmen", true);
        Browser owen = signedIn("owen", false);
        UUID theIdCarmensBrowserWillGet = UUID.nameUUIDFromBytes("browser signal 0".getBytes());

        assertThat(added(owen.save(owen.ticketFor("OPENING"), theIdCarmensBrowserWillGet, NO_TO_BOTH))).isEqualTo(2);
        carmen.settings();

        assertThat(carmen.record()).singleElement()
                .satisfies(entry -> assertThat(entry.get("cameFrom").asString()).isEqualTo("BROWSER_SIGNAL"));
    }

    @Test
    void nobodyCanAnswerAScreenThatWasShownToSomebodyElse() {
        Browser owen = signedIn("owen", false);
        Browser anna = signedIn("anna", false);

        var answer = anna.save(owen.ticketFor("OPENING"), UUID.randomUUID(), Map.of("ADS", "YES"));

        assertThat(answer.at("/errors/0/extensions/code").asString()).isEqualTo("NOT_ALLOWED");
        assertThat(anna.record()).isEmpty();
        assertThat(owen.record()).isEmpty();
    }

    private Browser signedIn(String person, boolean sendsGlobalPrivacyControl) {
        Browser browser = new Browser(port, sendsGlobalPrivacyControl);
        browser.signInAsNew(person);
        return browser;
    }

    private static int added(tools.jackson.databind.JsonNode answer) {
        return answer.at("/data/saveAnswers/added").asInt();
    }

    private static <T> List<T> atOnce(int times, Callable<T> task) throws Exception {
        try (ExecutorService threads = Executors.newFixedThreadPool(times)) {
            List<Future<T>> results = threads.invokeAll(IntStream.range(0, times).mapToObj(i -> task).toList());
            return results.stream().map(Future::resultNow).toList();
        }
    }
}
