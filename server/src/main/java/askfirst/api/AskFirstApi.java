package askfirst.api;

import askfirst.Refusal;
import askfirst.answers.Answers;
import askfirst.fairness.FairnessCheck;
import askfirst.people.Person;
import askfirst.people.Visitor;
import askfirst.record.AnswerRecord;
import askfirst.record.Tickets;
import askfirst.rules.Decision;
import askfirst.screens.ScreenBuilder;
import askfirst.screens.WordsLibrary;
import askfirst.types.Answer;
import askfirst.types.Part;
import askfirst.types.Presses;
import askfirst.types.Purpose;
import askfirst.types.RecordEntry;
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
import java.util.EnumMap;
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
    private final Tickets tickets;

    public AskFirstApi(Answers answers, AnswerRecord record, ScreenBuilder screens, WordsLibrary words,
            RecordReader reader, Tickets tickets) {
        this.answers = answers;
        this.record = record;
        this.screens = screens;
        this.words = words;
        this.reader = reader;
        this.tickets = tickets;
    }

    @DgsQuery
    public Screen screen(@InputArgument ScreenName name, DgsDataFetchingEnvironment request) {
        Visitor visitor = visitor(request);
        Map<Purpose, Decision> decisions = decisionsFor(visitor.person());
        Screen screen = screens.build(name, visitor, decisions);
        if (screen != null) {
            Map<Purpose, Answer> theirAnswers = new EnumMap<>(Purpose.class);
            decisions.forEach((purpose, decision) -> theirAnswers.put(purpose, decision.answerThatCounts()));
            FairnessCheck.refuseIfUnfair(screen.getParts(), theirAnswers, words.get(screen.getTextVersion(), screen.getLanguage()));
        }
        return screen;
    }

    /** The two methods below only run when a client asks for these fields. */
    @DgsData(parentType = "Screen", field = "ticket")
    public String ticket(DgsDataFetchingEnvironment request) {
        return tickets.issue(visitor(request).person(), request.<Screen>getSource());
    }

    @DgsData(parentType = "Screen", field = "presses")
    public Presses presses(DgsDataFetchingEnvironment request) {
        List<Part> parts = request.<Screen>getSource().getParts();
        Presses presses = new Presses(FairnessCheck.presses(parts, Answer.YES), FairnessCheck.presses(parts, Answer.NO));
        return presses.getYes() == null && presses.getNo() == null ? null : presses;
    }

    @DgsQuery
    public List<Setting> settings(DgsDataFetchingEnvironment request) {
        return settingsOf(visitor(request).person());
    }

    @DgsQuery
    public List<RecordEntry> myRecord(DgsDataFetchingEnvironment request) {
        return reader.everythingAbout(visitor(request).person());
    }

    @DgsMutation
    public SavedAnswers saveAnswers(@InputArgument SaveAnswersInput input, DgsDataFetchingEnvironment request) {
        Visitor visitor = visitor(request);
        Answers.Saved saved = answers.save(visitor, input);
        return new SavedAnswers(saved.added(), saved.yesNotTaken(), settingsOf(visitor.person()));
    }

    private List<Setting> settingsOf(Person person) {
        return decisionsFor(person).entrySet().stream()
                .map(d -> new Setting(d.getKey(), d.getValue().on(), d.getValue().why())).toList();
    }

    private Map<Purpose, Decision> decisionsFor(Person person) {
        return answers.decisions(person, record.newest(person));
    }

    private static Visitor visitor(DgsDataFetchingEnvironment request) {
        Visitor visitor = DgsContext.getCustomContext(request);
        if (visitor == null) {
            throw new Refusal(Refusal.Code.NOT_SIGNED_IN, "Nobody is signed in");
        }
        return visitor;
    }
}
