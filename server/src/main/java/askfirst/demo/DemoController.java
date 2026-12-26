package askfirst.demo;

import askfirst.Refusal;
import askfirst.api.VisitorContext;
import askfirst.people.People;
import askfirst.people.Person;
import askfirst.screens.TestGroup;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lets you be one of the made-up people. It stands in for a real sign in and has no password. A real
 * service would leave this folder out and ask its own accounts who is there, see People.
 */
@RestController
public class DemoController {

    public record DemoPerson(String id, String name, String home, String kind, String language, String testGroup) {}

    /** @param group A or B to land in that half of the test when starting over, or null to leave it to chance */
    public record SignIn(String person, boolean startOver, String group) {}

    private final People people;

    public DemoController(People people) {
        this.people = people;
    }

    @GetMapping("/demo/people")
    public List<DemoPerson> people() {
        return people.inDemo().stream().map(DemoController::show).toList();
    }

    @GetMapping("/demo/me")
    public ResponseEntity<DemoPerson> me(@CookieValue(name = VisitorContext.COOKIE, defaultValue = "") String token) {
        return people.signedInWith(token).map(p -> ResponseEntity.ok(show(p))).orElse(ResponseEntity.noContent().build());
    }

    @PostMapping("/demo/sign-in")
    public ResponseEntity<DemoPerson> signIn(@RequestBody SignIn wanted) {
        Person person = people.byId(wanted.person())
                .orElseThrow(() -> new Refusal(Refusal.Code.NOT_SIGNED_IN, "Nobody is called " + wanted.person()));
        if (wanted.startOver()) {
            person = people.copy(person, newId(person, Optional.ofNullable(wanted.group())));
        }
        // Not marked as secure, because the demo runs on http://localhost.
        ResponseCookie cookie = ResponseCookie.from(VisitorContext.COOKIE, people.signIn(person))
                .httpOnly(true).sameSite("Strict").path("/").build();
        return ResponseEntity.ok().header("Set-Cookie", cookie.toString()).body(show(person));
    }

    /** The group follows from the id, so to get a certain group we look for an id that lands there. */
    private static String newId(Person person, Optional<String> group) {
        String base = person.id().split("-")[0];
        while (true) {
            String id = base + "-" + UUID.randomUUID().toString().substring(0, 8);
            if (group.isEmpty() || TestGroup.of(id).equals(group.get())) {
                return id;
            }
        }
    }

    private static DemoPerson show(Person p) {
        return new DemoPerson(p.id(), p.name(), p.home(), p.kind().name(), p.language(), TestGroup.of(p.id()));
    }
}
