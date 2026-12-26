package askfirst.api;

import graphql.analysis.MaxQueryComplexityInstrumentation;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * A client may ask for any fields it likes, so there has to be a limit. Without one, a single request
 * could ask for the same screen a thousand times under different names.
 */
@Configuration
public class QueryLimit {

    /** The largest query of our own clients asks for about 60 fields. */
    static final int MOST_FIELDS = 150;

    /** Questions about the schema itself begin with two underscores and don't count. GraphiQL asks many. */
    @Bean
    public MaxQueryComplexityInstrumentation maxQueryComplexity() {
        return new MaxQueryComplexityInstrumentation(MOST_FIELDS,
                (field, below) -> field.getField().getName().startsWith("__") ? 0 : 1 + below);
    }
}
