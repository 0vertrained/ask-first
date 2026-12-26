package askfirst.api;

import static org.assertj.core.api.Assertions.assertThat;

import askfirst.Browser;
import askfirst.DatabaseTest;
import graphql.introspection.IntrospectionQuery;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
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

        anna.answer("OPENING", Map.of("ADS", "NO", "MEASUREMENT", "YES"));

        assertThat(anna.screen("OPENING").at("/data/screen").isNull()).isTrue();
        assertThat(why(anna)).containsExactly("off SAID_NO", "on SAID_YES");
    }

    @Test
    void takingAYesBackIsAsEasyAsGivingIt() {
        Browser owen = signedIn("owen", false);
        owen.answer("OPENING", Map.of("ADS", "YES", "MEASUREMENT", "YES"));

        JsonNode presses = owen.screen("CHOICES").at("/data/screen/presses");
        owen.answer("CHOICES", Map.of("ADS", "NO", "MEASUREMENT", "NO"));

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

        carmen.answer("CHOICES", Map.of("ADS", "NO", "MEASUREMENT", "NO"));

        assertThat(why(carmen)).containsExactly("off SAID_NO", "off SAID_NO");
    }

    /** CCPA regulations 7025(c)(1), (c)(5) and (c)(6). */
    @Test
    void theBrowsersNoAlsoCountsOnHerTvAndIsShownThere() {
        Browser laptop = new Browser(port, true);
        laptop.signInAsNew("carmen");
        Browser tv = new Browser(port, false);
        tv.signInAs(laptop.id());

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

        assertThat(theo.screen("OPENING").at("/data/screen").isNull()).isTrue();
        assertThat(ids(theo.screen("CHOICES"))).containsExactly("title", "intro", "back");
        assertThat(theo.screen("CHOICES").at("/data/screen/ticket").isNull()).as("no question, no ticket").isTrue();
        assertThat(why(theo)).containsExactly("off NEVER_FOR_CHILDREN", "off NEVER_FOR_CHILDREN");
    }

    @Test
    void theRecordSaysWhatWasAskedAndUnderWhichCircumstances() {
        Browser lucia = signedIn("lucia", false);
        lucia.answer("OPENING", Map.of("ADS", "NO"));

        JsonNode entry = lucia.record().get(0);

        assertThat(entry.get("question").asString()).isEqualTo("¿Podemos decir a nuestros socios publicitarios lo que ves?");
        assertThat(entry.get("language").asString()).isEqualTo("es");
        assertThat(entry.get("region").asString()).isEqualTo("EU");
        assertThat(entry.get("rule").asString()).isEqualTo("ASK_FIRST");
        assertThat(entry.get("textVersion").asInt()).isEqualTo(1);
        assertThat(entry.get("client").asString()).isEqualTo("test 1.0");
        assertThat(entry.get("testGroup").asString()).isIn("A", "B");
        assertThat(entry.get("savedAt").asString()).endsWith("Z");
    }

    @Test
    void theDownloadHoldsEverythingThatIsStoredAboutThePerson() {
        Browser lucia = signedIn("lucia", false);
        lucia.answer("OPENING", Map.of("ADS", "NO", "MEASUREMENT", "YES"));

        HttpResponse<String> file = lucia.get("/my-record.json");

        assertThat(file.headers().firstValue("Content-Disposition")).hasValueSatisfying(v -> assertThat(v).contains("my-record.json"));
        JsonNode everything = new tools.jackson.databind.json.JsonMapper().readTree(file.body());
        assertThat(everything.at("/person/name").asString()).isEqualTo("Lucía");
        assertThat(everything.get("screensShown")).hasSize(1);
        assertThat(everything.get("answers")).hasSize(2);
        assertThat(everything.at("/answers/0/question")).isEqualTo(lucia.record().at("/0/question"));
    }

    @Test
    void withoutSigningInThereIsNothingToSee() {
        Browser stranger = new Browser(port, false);

        assertThat(stranger.screen("CHOICES").at("/errors/0/extensions/code").asString()).isEqualTo("NOT_SIGNED_IN");
        assertThat(stranger.get("/my-record.json").statusCode()).isEqualTo(401);
    }

    @Test
    void nonsenseIsRefusedAndNothingIsStored() {
        Browser owen = signedIn("owen", false);
        String ticket = owen.ticketFor("OPENING");
        String id = UUID.randomUUID().toString();
        Map<String, String> yes = Map.of("purpose", "ADS", "answer", "YES");
        Map<String, String> no = Map.of("purpose", "ADS", "answer", "NO");

        assertThat(codeFor(owen, ticket, "not an id", "test 1.0", List.of(yes))).isEqualTo("MALFORMED");
        assertThat(codeFor(owen, "not a ticket", id, "test 1.0", List.of(yes))).isEqualTo("MALFORMED");
        assertThat(codeFor(owen, ticket, id, "x".repeat(41), List.of(yes))).isEqualTo("MALFORMED");
        assertThat(codeFor(owen, ticket, id, "test 1.0", List.of())).isEqualTo("MALFORMED");
        assertThat(codeFor(owen, ticket, id, "test 1.0", List.of(yes, no))).isEqualTo("MALFORMED");
        assertThat(codeFor(owen, UUID.randomUUID().toString(), id, "test 1.0", List.of(yes))).isEqualTo("NOT_ALLOWED");
        assertThat(owen.record()).isEmpty();
    }

    @Test
    void oneRequestCannotAskForTheSameScreenAHundredTimes() {
        Browser owen = signedIn("owen", false);
        String aHundredTimes = IntStream.range(0, 100).mapToObj(i -> "s" + i + ": screen(name: CHOICES) { language }")
                .collect(Collectors.joining(" ", "{ ", " }"));

        JsonNode answer = owen.ask(aHundredTimes, Map.of());

        assertThat(answer.at("/errors/0/message").asString()).contains("maximum query complexity");
        assertThat(answer.has("data") && !answer.get("data").isNull()).isFalse();
    }

    /** GraphiQL asks for the whole schema at once, and that is a very long query. */
    @Test
    void theLimitDoesNotStopQuestionsAboutTheSchema() {
        JsonNode answer = signedIn("owen", false).ask(IntrospectionQuery.INTROSPECTION_QUERY, Map.of());

        assertThat(answer.has("errors")).isFalse();
        assertThat(answer.at("/data/__schema/types").size()).isGreaterThan(20);
    }

    private static String codeFor(Browser browser, String ticket, String submission, String client, List<Map<String, String>> answers) {
        return browser.ask("mutation($input: SaveAnswersInput!) { saveAnswers(input: $input) { added } }", Map.of("input",
                        Map.of("ticket", ticket, "submissionId", submission, "client", client, "answers", answers)))
                .at("/errors/0/extensions/code").asString();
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

    private static Stream<JsonNode> stream(JsonNode list) {
        return StreamSupport.stream(list.spliterator(), false);
    }
}
