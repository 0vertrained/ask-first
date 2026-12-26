package askfirst.api;

import static org.assertj.core.api.Assertions.assertThat;

import askfirst.Browser;
import askfirst.DatabaseTest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;

/** What a client sees, from the first screen to taking an answer back. */
@DatabaseTest
class AskFirstApiTest {

    @LocalServerPort
    int port;

    @Test
    void annaInBerlinIsAskedAnswersAndIsNotAskedAgain() {
        Browser anna = signedIn("anna", false);

        assertThat(ids(anna.screen("OPENING"))).contains("ads", "measurement", "save");
        assertThat(why(anna)).containsExactly("off NOT_ANSWERED_YET", "off NOT_ANSWERED_YET");

        anna.save(UUID.randomUUID(), Map.of("ADS", "NO", "MEASUREMENT", "YES"));

        assertThat(anna.screen("OPENING").at("/data/screen").isNull()).isTrue();
        assertThat(why(anna)).containsExactly("off SAID_NO", "on SAID_YES");
    }

    @Test
    void takingAYesBackIsAsEasyAsGivingIt() {
        Browser owen = signedIn("owen", false);
        owen.save(UUID.randomUUID(), Map.of("ADS", "YES", "MEASUREMENT", "YES"));

        JsonNode presses = owen.screen("CHOICES").at("/data/screen/presses");
        owen.save(UUID.randomUUID(), Map.of("ADS", "NO", "MEASUREMENT", "NO"));

        assertThat(presses.get("yes").asInt()).isEqualTo(3);
        assertThat(presses.get("no").asInt()).isEqualTo(3);
        assertThat(why(owen)).containsExactly("off SAID_NO", "off SAID_NO");
        assertThat(owen.record()).as("both answers stay on record").hasSize(4);
    }

    @Test
    void inCaliforniaItIsOnUntilCarmenSaysNo() {
        Browser carmen = signedIn("carmen", false);

        assertThat(carmen.screen("OPENING").at("/data/screen").isNull()).isTrue();
        assertThat(why(carmen)).containsExactly("on ON_UNTIL_NO", "on ON_UNTIL_NO");

        carmen.save(UUID.randomUUID(), Map.of("ADS", "NO", "MEASUREMENT", "NO"));

        assertThat(why(carmen)).containsExactly("off SAID_NO", "off SAID_NO");
    }

    /** CCPA regulations 7025(c)(1), (c)(5) and (c)(6). */
    @Test
    void theBrowsersNoAlsoCountsOnHerTvAndIsShownThere() {
        Browser laptop = new Browser(port, true);
        String carmen = laptop.signInAsNew("carmen");
        Browser tv = new Browser(port, false);
        tv.signInAs(carmen);

        assertThat(why(laptop)).containsExactly("off BROWSER_SAID_NO", "on ON_UNTIL_NO");
        assertThat(why(tv)).containsExactly("off BROWSER_SAID_NO", "on ON_UNTIL_NO");
        assertThat(words(tv.screen("FOOTER"))).contains("Opt-out request honored");
    }

    /** In Europe the signal has no legal force of its own, and nothing is on without a yes anyway. */
    @Test
    void theBrowsersSignalIsNotStoredWhereNoRuleSaysSo() {
        Browser anna = signedIn("anna", true);

        anna.settings();

        assertThat(anna.record()).isEmpty();
    }

    @Test
    void aChildIsAskedNothingAndCannotAnswer() {
        Browser theo = signedIn("theo", false);

        JsonNode answer = theo.save(UUID.randomUUID(), Map.of("ADS", "YES"));

        assertThat(theo.screen("OPENING").at("/data/screen").isNull()).isTrue();
        assertThat(ids(theo.screen("CHOICES"))).containsExactly("title", "intro", "back");
        assertThat(answer.at("/errors/0/extensions/code").asString()).isEqualTo("NOT_ALLOWED");
        assertThat(why(theo)).containsExactly("off NEVER_FOR_CHILDREN", "off NEVER_FOR_CHILDREN");
    }

    @Test
    void theRecordSaysWhatWasAskedAndUnderWhichCircumstances() {
        Browser lucia = signedIn("lucia", false);
        lucia.save(UUID.randomUUID(), Map.of("ADS", "NO"));

        JsonNode entry = lucia.record().get(0);

        assertThat(entry.get("question").asString()).isEqualTo("¿Podemos decir a nuestros socios publicitarios lo que ves?");
        assertThat(entry.get("language").asString()).isEqualTo("es");
        assertThat(entry.get("region").asString()).isEqualTo("EU");
        assertThat(entry.get("textVersion").asInt()).isEqualTo(1);
        assertThat(entry.get("client").asString()).isEqualTo("test 1.0");
        assertThat(entry.get("testGroup").asString()).isIn("A", "B");
        assertThat(entry.get("savedAt").asString()).endsWith("Z");
    }

    @Test
    void theDownloadHoldsTheSameRecord() {
        Browser lucia = signedIn("lucia", false);
        lucia.save(UUID.randomUUID(), Map.of("ADS", "NO", "MEASUREMENT", "YES"));

        HttpResponse<String> file = lucia.get("/my-record.json");

        assertThat(file.headers().firstValue("Content-Disposition")).hasValueSatisfying(v -> assertThat(v).contains("my-record.json"));
        assertThat(new tools.jackson.databind.json.JsonMapper().readTree(file.body()).get("answers")).isEqualTo(lucia.record());
    }

    @Test
    void withoutSigningInThereIsNothingToSee() {
        Browser stranger = new Browser(port, false);

        assertThat(stranger.screen("CHOICES").at("/errors/0/extensions/code").asString()).isEqualTo("NOT_SIGNED_IN");
        assertThat(stranger.get("/my-record.json").statusCode()).isEqualTo(401);
    }

    @Test
    void wordsThatNeverExistedAreRefused() {
        Browser owen = signedIn("owen", false);

        JsonNode answer = owen.save(UUID.randomUUID(), 99, Map.of("ADS", "YES"));

        assertThat(answer.at("/errors/0/extensions/code").asString()).isEqualTo("UNKNOWN_WORDS");
        assertThat(owen.record()).isEmpty();
    }

    @Test
    void nonsenseIsRefusedAndNothingIsStored() {
        Browser owen = signedIn("owen", false);
        String save = "mutation($input: SaveAnswersInput!) { saveAnswers(input: $input) { added } }";
        List<Map<String, String>> yes = List.of(Map.of("purpose", "ADS", "answer", "YES"));
        String id = UUID.randomUUID().toString();

        JsonNode noId = owen.ask(save, Map.of("input", Map.of(
                "submissionId", "not an id", "textVersion", 1, "client", "test 1.0", "answers", yes)));
        JsonNode longName = owen.ask(save, Map.of("input", Map.of(
                "submissionId", id, "textVersion", 1, "client", "x".repeat(41), "answers", yes)));
        JsonNode yesAndNo = owen.ask(save, Map.of("input", Map.of(
                "submissionId", id, "textVersion", 1, "client", "test 1.0", "answers",
                List.of(yes.getFirst(), Map.of("purpose", "ADS", "answer", "NO")))));

        assertThat(noId.at("/errors/0/extensions/code").asString()).isEqualTo("MALFORMED");
        assertThat(longName.at("/errors/0/extensions/code").asString()).isEqualTo("MALFORMED");
        assertThat(yesAndNo.at("/errors/0/extensions/code").asString()).isEqualTo("SUBMISSION_REUSED");
        assertThat(owen.record()).isEmpty();
    }

    private Browser signedIn(String person, boolean sendsGlobalPrivacyControl) {
        Browser browser = new Browser(port, sendsGlobalPrivacyControl);
        browser.signInAsNew(person);
        return browser;
    }

    private static List<String> why(Browser browser) {
        return stream(browser.settings()).map(s -> (s.get("on").asBoolean() ? "on " : "off ") + s.get("why").asString()).toList();
    }

    private static List<String> ids(JsonNode answer) {
        return stream(answer.at("/data/screen/parts")).map(p -> p.get("id").asString()).toList();
    }

    private static List<String> words(JsonNode answer) {
        return stream(answer.at("/data/screen/parts")).map(p -> p.get("inWords").asString()).toList();
    }

    private static java.util.stream.Stream<JsonNode> stream(JsonNode list) {
        return StreamSupport.stream(list.spliterator(), false);
    }
}
