package askfirst.api;

import askfirst.Refusal;
import graphql.GraphQLError;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.web.bind.annotation.ControllerAdvice;

/**
 * GraphQL answers with status 200 even when something is refused. The reason is in the list of errors,
 * with a code the client can act on. In REST this would be the status code.
 */
@ControllerAdvice
public class Refusals {

    private static final Logger log = LoggerFactory.getLogger(Refusals.class);

    /** Anything unexpected goes to our log and not to the client, which could learn from it how we are built. */
    @GraphQlExceptionHandler
    public GraphQLError unexpected(Exception e) {
        log.error("Unexpected", e);
        return GraphQLError.newError().errorType(ErrorType.INTERNAL_ERROR).message("Something went wrong on our side")
                .extensions(Map.of("code", "INTERNAL")).build();
    }

    @GraphQlExceptionHandler
    public GraphQLError refused(Refusal refusal) {
        log.warn("Refused, {}: {}", refusal.code(), refusal.getMessage());
        return GraphQLError.newError()
                .errorType(refusal.code() == Refusal.Code.NOT_SIGNED_IN ? ErrorType.UNAUTHORIZED : ErrorType.BAD_REQUEST)
                .message(refusal.getMessage())
                .extensions(Map.of("code", refusal.code().name()))
                .build();
    }
}
