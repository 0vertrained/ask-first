package askfirst.screens;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * Words that people have answered to never change. The record says "version 1", and that only means
 * something while version 1 still says the same. Flyway guards its migrations the same way, with a
 * checksum.
 */
class PublishedWordsTest {

    /** version/language → checksum */
    private final Map<String, String> published = published();
    private final Map<String, String> found = found();

    PublishedWordsTest() throws Exception {}

    @Test
    void everyVersionIsPublished() {
        String missing = found.entrySet().stream()
                .filter(words -> !published.containsKey(words.getKey()))
                .map(words -> words.getKey() + " " + words.getValue())
                .collect(Collectors.joining("\n"));
        if (!missing.isEmpty()) {
            fail("There are new words. If they are final, add this to server/src/test/resources/published-words.txt:\n" + missing);
        }
    }

    @Test
    void publishedWordsAreUntouched() {
        published.forEach((name, checksum) -> {
            if (!found.containsKey(name)) {
                fail("words/%s.yaml is gone, and the record still points to it. Put it back.", name);
            }
            if (!checksum.equals(found.get(name))) {
                fail("words/%s.yaml has changed after it was published. People have answered to it, so put it back "
                        + "and write a new version.", name);
            }
        });
        assertThat(published).isNotEmpty();
    }

    private static Map<String, String> published() throws IOException {
        Map<String, String> published = new TreeMap<>();
        new ClassPathResource("published-words.txt").getContentAsString(StandardCharsets.UTF_8).lines()
                .filter(line -> !line.isBlank())
                .map(line -> line.strip().split(" +")).forEach(line -> published.put(line[0], line[1]));
        return published;
    }

    private static Map<String, String> found() throws Exception {
        Map<String, String> found = new TreeMap<>();
        for (Resource file : new PathMatchingResourcePatternResolver().getResources("classpath*:words/*/*.yaml")) {
            String[] path = file.getURL().getPath().replace(".yaml", "").split("/");
            byte[] checksum = MessageDigest.getInstance("SHA-256").digest(file.getContentAsByteArray());
            found.put(path[path.length - 2] + "/" + path[path.length - 1], HexFormat.of().formatHex(checksum));
        }
        return found;
    }
}
