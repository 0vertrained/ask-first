package askfirst.api;

import askfirst.Refusal;
import askfirst.answers.Answers;
import askfirst.demo.UnfairExamples;
import askfirst.fairness.FairnessCheck;
import askfirst.people.Person;
import askfirst.people.Visitor;
import askfirst.record.AnswerRecord;
import askfirst.record.StoredAnswer;
import askfirst.screens.ScreenBuilder;
import askfirst.screens.WordsLibrary;
import askfirst.types.Presses;
import askfirst.types.Purpose;
import askfirst.types.RecordEntry;
import askfirst.types.RefusedExample;
import askfirst.types.SaveAnswersInput;
import askfirst.types.SavedAnswers;
import askfirst.types.Screen;
import askfirst.types.ScreenName;
import askfirst.types.Setting;
import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsData;
import com.netflix.graphql.dgs.DgsDataFetchingEnvironment;
import com.netflix.graphql.dgs.DgsMutation;
import com.netflix.graphql.dgs.DgsQuery;
import com.netflix.graphql.dgs.InputArgument;
import com.netflix.graphql.dgs.context.DgsContext;
import java.util.List;
import java.util.Map;

/**
 * One method for each field of Query and Mutation in screens.graphqls, the way a REST controller has
 * one for each path. DGS calls the ones a query asks for.
 */
@DgsComponent
public class AskFirstApi {

    private final Answers answers;
    private final AnswerRecord record;
    private final ScreenBuilder screens;
    private final WordsLibrary words;
    private final RecordReader reader;
    private final UnfairExamples examples;

    public AskFirstApi(Answers answers, AnswerRecord record, ScreenBuilder screens, WordsLibrary words,
            RecordReader reader, UnfairExamples examples) {
        this.answers = answers;
        this.record = record;
        this.screens = screens;
        this.words = words;
        this.reader = reader;
        this.examples = examples;
    }

    @DgsQuery
    public Screen screen(@InputArgument ScreenName name, DgsDataFetchingEnvironment request) {
        Visitor visitor = visitor(request);
        // Read once, so that the screen and the check go by the same answers.
        Map<Purpose, StoredAnswer> newest = record.newest(visitor.person());
        Screen screen = screens.build(name, visitor, answers.decisions(visitor.person(), newest));
        if (screen != null) {
            FairnessCheck.refuseIfUnfair(screen, newest, words.get(screen.getTextVersion(), screen.getLanguage()));
        }
        return screen;
    }

    /** Only runs when a client asks for this field. */
    @DgsData(parentType = "Screen", field = "presses")
    public Presses presses(DgsDataFetchingEnvironment request) {
        return FairnessCheck.presses(request.<Screen>getSource());
    }

    @DgsQuery
    public List<Setting> settings(DgsDataFetchingEnvironment request) {
        return settingsOf(visitor(request).person());
    }

    @DgsQuery
    public List<RecordEntry> myRecord(DgsDataFetchingEnvironment request) {
        return reader.everythingAbout(visitor(request).person());
    }

    @DgsQuery
    public List<RefusedExample> refusedExamples() {
        return examples.all();
    }

    @DgsMutation
    public SavedAnswers saveAnswers(@InputArgument SaveAnswersInput input, DgsDataFetchingEnvironment request) {
        Visitor visitor = visitor(request);
        int added = answers.save(visitor, input);
        return new SavedAnswers(added, settingsOf(visitor.person()));
    }

    private List<Setting> settingsOf(Person person) {
        return answers.decisions(person, record.newest(person)).entrySet().stream()
                .map(d -> new Setting(d.getKey(), d.getValue().on(), d.getValue().why())).toList();
    }

    private static Visitor visitor(DgsDataFetchingEnvironment request) {
        Visitor visitor = DgsContext.getCustomContext(request);
        if (visitor == null) {
            throw new Refusal(Refusal.Code.NOT_SIGNED_IN, "Nobody is signed in");
        }
        return visitor;
    }
}
