package askfirst.demo;

import askfirst.types.RefusedExample;
import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsQuery;
import java.util.List;

/** The part of the schema that only the demo page uses, see demo.graphqls. */
@DgsComponent
public class DemoApi {

    private final UnfairExamples examples;

    public DemoApi(UnfairExamples examples) {
        this.examples = examples;
    }

    @DgsQuery
    public List<RefusedExample> refusedExamples() {
        return examples.all();
    }
}
