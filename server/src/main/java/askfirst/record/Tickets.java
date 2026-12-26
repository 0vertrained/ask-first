package askfirst.record;

import askfirst.people.Person;
import askfirst.screens.TestGroup;
import askfirst.types.Choice;
import askfirst.types.Purpose;
import askfirst.types.Screen;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Writes down every screen with a question that is handed out. An answer has to name its ticket, so
 * what somebody was asked comes from our own notes and not from the client. Showing the same person the
 * same screen again gives the same ticket.
 */
@Repository
public class Tickets {

    private final JdbcClient db;

    public Tickets(JdbcClient db) {
        this.db = db;
    }

    /** @return the id of the ticket, or null if this screen asks nothing */
    public String issue(Person person, Screen screen) {
        String[] purposes = screen.getParts().stream()
                .filter(Choice.class::isInstance).map(part -> ((Choice) part).getPurpose().name()).toArray(String[]::new);
        if (purposes.length == 0) {
            return null;
        }
        Map<String, Object> shown = Map.of(
                "person", person.id(),
                "screen", screen.getName().name(),
                "purposes", purposes,
                "textVersion", screen.getTextVersion(),
                "language", screen.getLanguage(),
                "test", TestGroup.TODAYS_TEST,
                "testGroup", screen.getTestGroup());
        db.sql("""
                        INSERT INTO ticket (person_id, screen, purposes, text_version, language, test, test_group)
                        VALUES (:person, :screen, :purposes, :textVersion, :language, :test, :testGroup)
                        ON CONFLICT DO NOTHING
                        """)
                .params(shown).update();
        return db.sql("""
                        SELECT id FROM ticket
                        WHERE person_id = :person AND screen = :screen AND purposes = :purposes::text[] AND text_version = :textVersion
                          AND language = :language AND test = :test AND test_group = :testGroup
                        """)
                .params(shown).query(UUID.class).single().toString();
    }

    /** Only finds tickets of this person. */
    public Optional<Ticket> find(Person person, UUID id) {
        return db.sql("SELECT ticket.*, id AS ticket_id FROM ticket WHERE id = :id AND person_id = :person")
                .param("id", id).param("person", person.id()).query((row, n) -> read(row)).optional();
    }

    /** Every screen that was handed to this person, newest first. */
    public List<Ticket> all(Person person) {
        return db.sql("SELECT ticket.*, id AS ticket_id FROM ticket WHERE person_id = :person ORDER BY shown_at DESC")
                .param("person", person.id()).query((row, n) -> read(row)).list();
    }

    /** The versions of the words that anybody was ever asked with. */
    public List<Integer> versionsShown() {
        return db.sql("SELECT DISTINCT text_version FROM ticket").query(Integer.class).list();
    }

    static Ticket read(ResultSet row) throws SQLException {
        return new Ticket(
                row.getObject("ticket_id", UUID.class),
                row.getString("screen"),
                Arrays.stream((String[]) row.getArray("purposes").getArray()).map(Purpose::valueOf).collect(Collectors.toSet()),
                row.getInt("text_version"),
                row.getString("language"),
                row.getString("test_group"),
                row.getObject("shown_at", OffsetDateTime.class));
    }
}
