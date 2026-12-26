package askfirst.api;

import askfirst.people.Person;
import askfirst.people.Visitor;
import askfirst.record.Ticket;
import askfirst.record.Tickets;
import askfirst.types.RecordEntry;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Everything stored about a person, as a file: who we think they are, what they answered and which
 * screens they were shown. This is plain REST, because a download is what a link and a GET are good at.
 */
@RestController
public class RecordDownload {

    public record Everything(Person person, List<RecordEntry> answers, List<Ticket> screensShown) {}

    private final VisitorContext visitors;
    private final RecordReader reader;
    private final Tickets tickets;

    public RecordDownload(VisitorContext visitors, RecordReader reader, Tickets tickets) {
        this.visitors = visitors;
        this.reader = reader;
        this.tickets = tickets;
    }

    @GetMapping("/my-record.json")
    public ResponseEntity<Everything> download(HttpServletRequest request) {
        Visitor visitor = visitors.of(request);
        if (visitor == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Person person = visitor.person();
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"my-record.json\"")
                .header("Cache-Control", "no-store")
                .body(new Everything(person, reader.everythingAbout(person), tickets.all(person)));
    }
}
