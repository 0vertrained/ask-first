package askfirst.api;

import askfirst.answers.Answers;
import askfirst.people.People;
import askfirst.people.Person;
import askfirst.people.Visitor;
import com.netflix.graphql.dgs.context.DgsCustomContextBuilderWithRequest;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.util.WebUtils;

/**
 * Works out who is asking, once for each request, before any part of the query runs. No query takes
 * the id of a person, so nobody can ask for somebody else's record.
 *
 * <p>The browser's signal is dealt with here too. It counts whatever the request is about.
 */
@Component
public class VisitorContext implements DgsCustomContextBuilderWithRequest<Visitor> {

    public static final String COOKIE = "ask_first_session";

    private final People people;
    private final Answers answers;

    public VisitorContext(People people, Answers answers) {
        this.people = people;
        this.answers = answers;
    }

    @Override
    public Visitor build(Map<String, ?> extensions, HttpHeaders headers, WebRequest webRequest) {
        return webRequest instanceof ServletWebRequest servlet ? of(servlet.getRequest()) : null;
    }

    /** @return who is asking, or null if nobody is signed in */
    public Visitor of(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, COOKIE);
        Person person = cookie == null ? null : people.signedInWith(cookie.getValue()).orElse(null);
        if (person == null) {
            return null;
        }
        boolean browserSaysNo = browserSaysNo(request);
        if (browserSaysNo) {
            answers.honorBrowserSignal(person);
        }
        return new Visitor(person, browserSaysNo);
    }

    /**
     * Browsers with Global Privacy Control send "Sec-GPC: 1". A page isn't allowed to set that header
     * itself, so the switch on the demo page sends one of its own.
     */
    private static boolean browserSaysNo(HttpServletRequest request) {
        return "1".equals(request.getHeader("Sec-GPC")) || "1".equals(request.getHeader("Demo-GPC"));
    }
}
