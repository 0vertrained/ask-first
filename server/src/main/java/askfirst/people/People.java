package askfirst.people;

import askfirst.types.Region;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The made-up people and who is signed in as whom. A real service would ask its accounts instead. */
@Repository
public class People {

    private static final RowMapper<Person> PERSON = (row, n) -> new Person(
            row.getString("id"), row.getString("name"), row.getString("home"),
            Region.valueOf(row.getString("region")), Kind.valueOf(row.getString("kind")), row.getString("language"));

    private final JdbcClient db;

    public People(JdbcClient db) {
        this.db = db;
    }

    public Optional<Person> signedInWith(String token) {
        UUID id;
        try {
            id = UUID.fromString(token);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        return db.sql("SELECT p.* FROM demo_session s JOIN person p ON p.id = s.person_id WHERE s.token = :token")
                .param("token", id).query(PERSON).optional();
    }

    public String signIn(Person person) {
        return db.sql("INSERT INTO demo_session (person_id) VALUES (:person) RETURNING token")
                .param("person", person.id()).query(UUID.class).single().toString();
    }

    public Optional<Person> byId(String id) {
        return db.sql("SELECT * FROM person WHERE id = :id").param("id", id).query(PERSON).optional();
    }

    public List<Person> inDemo() {
        return db.sql("SELECT * FROM person WHERE demo_place IS NOT NULL ORDER BY demo_place").query(PERSON).list();
    }

    /** Nobody's answers can be deleted, so starting over means a new person who is just like the old one. */
    public Person copy(Person original, String newId) {
        db.sql("""
                        INSERT INTO person (id, name, home, region, kind, language)
                        SELECT :newId, name, home, region, kind, language FROM person WHERE id = :id
                        """)
                .param("newId", newId).param("id", original.id()).update();
        return byId(newId).orElseThrow();
    }
}
