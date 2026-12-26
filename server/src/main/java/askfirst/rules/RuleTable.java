package askfirst.rules;

import askfirst.people.Kind;
import askfirst.types.Purpose;
import askfirst.types.Region;
import askfirst.types.RuleMode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * The rules, read from rules.csv. They are data, so when a law changes, one row changes.
 * The server doesn't start if a row is missing, twice there or misspelled.
 */
@Component
public class RuleTable {

    private record Key(Region region, Kind kind, Purpose purpose) {}

    private final Map<Key, Rule> rules = new HashMap<>();

    public RuleTable() throws IOException {
        String csv = new ClassPathResource("rules.csv").getContentAsString(StandardCharsets.UTF_8);
        for (String line : csv.lines().skip(1).toList()) {
            String[] cell = line.split(",");
            Key key = new Key(Region.valueOf(cell[0]), Kind.valueOf(cell[1]), Purpose.valueOf(cell[2]));
            Rule rule = new Rule(RuleMode.valueOf(cell[3]), cell[4].equals("yes"), cell[5]);
            if (rules.put(key, rule) != null) {
                throw new IllegalStateException("rules.csv has two rows for " + key);
            }
        }
        for (Region region : Region.values()) {
            for (Kind kind : Kind.values()) {
                for (Purpose purpose : Purpose.values()) {
                    ruleFor(region, kind, purpose);
                }
            }
        }
    }

    public Rule ruleFor(Region region, Kind kind, Purpose purpose) {
        Key key = new Key(region, kind, purpose);
        Rule rule = rules.get(key);
        if (rule == null) {
            throw new IllegalStateException("rules.csv has no row for " + key);
        }
        return rule;
    }
}
