package askfirst.api;

import askfirst.people.Visitor;
import askfirst.types.RecordEntry;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The same record as a file. This is plain REST, because a download is what a link and a GET are good at. */
@RestController
public class RecordDownload {

    public record MyRecord(String name, List<RecordEntry> answers) {}

    private final VisitorContext visitors;
    private final RecordReader reader;

    public RecordDownload(VisitorContext visitors, RecordReader reader) {
        this.visitors = visitors;
        this.reader = reader;
    }

    @GetMapping("/my-record.json")
    public ResponseEntity<MyRecord> download(HttpServletRequest request) {
        Visitor visitor = visitors.of(request);
        if (visitor == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"my-record.json\"")
                .header("Cache-Control", "no-store")
                .body(new MyRecord(visitor.person().name(), reader.everythingAbout(visitor.person())));
    }
}
