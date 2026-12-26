package askfirst.screens;

import askfirst.types.Purpose;
import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * All versions of all words. Old versions stay, because the record says "version 1" and somebody may
 * want to know what version 1 said.
 */
@Component
public class WordsLibrary {

    private static final String FALLBACK = "en";

    /** version → language → words */
    private final TreeMap<Integer, Map<String, Words>> versions = new TreeMap<>();

    @Autowired
    public WordsLibrary() throws IOException {
        this("words");
    }

    /** @param folder where to look, so that the tests can bring words of their own */
    public WordsLibrary(String folder) throws IOException {
        // A missing or misspelled line stops the server from starting, instead of leaving a gap on a screen.
        YAMLMapper yaml = YAMLMapper.builder()
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES)
                .build();
        for (Resource file : new PathMatchingResourcePatternResolver().getResources("classpath*:" + folder + "/*/*.yaml")) {
            String[] path = file.getURL().getPath().split("/");
            int version = Integer.parseInt(path[path.length - 2]);
            String language = path[path.length - 1].replace(".yaml", "");
            Words words = yaml.readValue(file.getContentAsByteArray(), Words.class);
            if (words.questions().size() != Purpose.values().length) {
                throw new IllegalStateException(file + " doesn't have a question for every purpose");
            }
            versions.computeIfAbsent(version, v -> new TreeMap<>()).put(language, words);
        }
        versions.forEach((version, languages) -> {
            if (!languages.containsKey(FALLBACK)) {
                throw new IllegalStateException("Version " + version + " has no words in " + FALLBACK);
            }
        });
    }

    public int newestVersion() {
        return versions.lastKey();
    }

    public boolean hasVersion(int version) {
        return versions.containsKey(version);
    }

    /** Whether today's words ask something else than this version did. Only then people are asked again. */
    public boolean changedSince(int version, String language, Purpose purpose) {
        return !get(version, language).questions().get(purpose).equals(get(newestVersion(), language).questions().get(purpose));
    }

    /** The language a person really gets. English, if we don't have theirs. */
    public String languageFor(String wanted) {
        return versions.lastEntry().getValue().containsKey(wanted) ? wanted : FALLBACK;
    }

    public Words get(int version, String language) {
        Map<String, Words> languages = versions.get(version);
        return languages.getOrDefault(language, languages.get(FALLBACK));
    }

    public Iterable<String> languages() {
        return versions.lastEntry().getValue().keySet();
    }
}
