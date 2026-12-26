package askfirst;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Talks to the server the way a browser does: over HTTP, with a cookie and nothing else to say who it is. */
public final class Browser {

    private static final JsonMapper JSON = new JsonMapper();

    private final String server;
    private final HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    private final boolean sendsGlobalPrivacyControl;
    private String id;

    public Browser(int port, boolean sendsGlobalPrivacyControl) {
        this.server = "http://localhost:" + port;
        this.sendsGlobalPrivacyControl = sendsGlobalPrivacyControl;
    }

    /** Signs in as a new person who is just like the given one, so that tests don't get in each other's way. */
    public void signInAsNew(String person) {
        id = post("/demo/sign-in", Map.of("person", person, "startOver", true)).get("id").asString();
    }

    public void signInAs(String person) {
        id = post("/demo/sign-in", Map.of("person", person, "startOver", false)).get("id").asString();
    }

    public String id() {
        return id;
    }

    /** @return the whole answer, with "data" and maybe "errors" */
    public JsonNode ask(String query, Map<String, ?> variables) {
        return post("/graphql", Map.of("query", query, "variables", variables));
    }

    public JsonNode screen(String name) {
        return ask("""
                query($name: ScreenName!) {
                  screen(name: $name) {
                    ticket textVersion testGroup presses { yes no }
                    parts { __typename id inWords ... on Choice { purpose yes { picked } no { picked } } }
                  }
                }
                """, Map.of("name", name));
    }

    /** Opens a screen and answers it, the way a person does. */
    public JsonNode answer(String screen, Map<String, String> answers) {
        return save(ticketFor(screen), UUID.randomUUID(), answers);
    }

    public String ticketFor(String screen) {
        return screen(screen).at("/data/screen/ticket").asString();
    }

    public JsonNode save(String ticket, UUID submission, Map<String, String> answers) {
        return ask("""
                mutation($input: SaveAnswersInput!) {
                  saveAnswers(input: $input) { added yesNotTaken settings { purpose on why } }
                }
                """, Map.of("input", Map.of("ticket", ticket, "submissionId", submission, "client", "test 1.0",
                "answers", answers.entrySet().stream()
                        .map(a -> Map.of("purpose", a.getKey(), "answer", a.getValue())).toList())));
    }

    public JsonNode settings() {
        return ask("{ settings { purpose on why } }", Map.of()).at("/data/settings");
    }

    public JsonNode record() {
        return ask("{ myRecord { purpose answer cameFrom question textVersion language region rule testGroup client savedAt } }",
                Map.of()).at("/data/myRecord");
    }

    public HttpResponse<String> get(String path) {
        return send(request(path).GET());
    }

    private JsonNode post(String path, Map<String, ?> body) {
        String json = JSON.writeValueAsString(body);
        HttpResponse<String> answer = send(request(path).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)));
        if (answer.statusCode() != 200) {
            throw new IllegalStateException(path + " answered " + answer.statusCode() + " " + answer.body());
        }
        return JSON.readTree(answer.body());
    }

    private HttpRequest.Builder request(String path) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(server + path));
        return sendsGlobalPrivacyControl ? request.header("Sec-GPC", "1") : request;
    }

    private HttpResponse<String> send(HttpRequest.Builder request) {
        try {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
