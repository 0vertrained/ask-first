package askfirst;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AskFirst {

    public static void main(String[] args) {
        if (List.of(args).contains("migrate")) {
            migrate();
        } else {
            SpringApplication.run(AskFirst.class, args);
        }
    }

    /**
     * Creates or updates the tables and ends. This runs once before the server starts, as the user who
     * owns the tables. The server itself never gets that password, so it can't change the record even
     * if somebody took it over.
     */
    private static void migrate() {
        ((Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME)).setLevel(Level.WARN);
        String url = "jdbc:postgresql://" + System.getenv("DB_HOST") + ":5432/ask_first";
        var result = Flyway.configure().dataSource(url, "ask_first_owner", System.getenv("DB_OWNER_PASSWORD")).load().migrate();
        System.out.println("The tables are ready, " + result.migrationsExecuted + " steps were new");
    }
}
