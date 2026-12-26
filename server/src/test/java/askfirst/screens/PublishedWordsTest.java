package askfirst.screens;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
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

    @Test
    void publishedWordsAreUntouched() throws Exception {
        Map<String, String> published = published();
        Map<String, String> found = found();

        found.forEach((name, checksum) -> {
            assertThat(published).as("words/%s.yaml is new. If its words are final, add this line to "
                    + "src/test/resources/published-words.txt: %s %s", name, name, checksum).containsKey(name);
            assertThat(checksum).as("words/%s.yaml was changed after it was published. People have answered to "
                    + "it, so put it back and write a new version instead", name).isEqualTo(published.get(name));
        });
        assertThat(found.keySet()).as("the record still points to published words, so none may be removed")
                .containsAll(published.keySet());
    }

    private static Map<String, String> published() throws IOException {
        Map<String, String> published = new HashMap<>();
        new ClassPathResource("published-words.txt").getContentAsString(StandardCharsets.UTF_8).lines()
                .map(line -> line.split(" ")).forEach(line -> published.put(line[0], line[1]));
        return published;
    }

    private static Map<String, String> found() throws Exception {
        Map<String, String> found = new HashMap<>();
        for (Resource file : new PathMatchingResourcePatternResolver().getResources("classpath*:words/*/*.yaml")) {
            String[] path = file.getURL().getPath().replace(".yaml", "").split("/");
            byte[] checksum = MessageDigest.getInstance("SHA-256").digest(file.getContentAsByteArray());
            found.put(path[path.length - 2] + "/" + path[path.length - 1], HexFormat.of().formatHex(checksum));
        }
        return found;
    }
}
