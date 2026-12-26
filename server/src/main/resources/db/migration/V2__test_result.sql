-- The question the test asks: after which way of asking do fewer people change their mind?
-- It does not count who says yes more often. A screen that talks people into a yes would win that.
--
-- It looks at people who were asked when they opened the app. Everybody gets the same 30 days, counted
-- from the first time they were asked, and whoever hasn't had them yet isn't in here.
--
--   people_asked        saw the question
--   people_answered     gave an answer. If one way of asking scares people off, it shows here
--   people_who_changed  later gave the opposite answer to the same words
CREATE VIEW test_result AS
WITH asked AS (
    SELECT person_id, test, test_group, min(shown_at) AS since
    FROM ticket
    WHERE screen = 'OPENING'
    GROUP BY person_id, test, test_group
    HAVING min(shown_at) <= now() - interval '30 days'
),
answers AS (
    SELECT a.id, a.person_id, a.purpose, a.answer, a.saved_at, t.text_version
    FROM answer a
    JOIN ticket t ON t.id = a.ticket_id
)
SELECT asked.test,
       asked.test_group,
       count(*) AS people_asked,
       count(*) FILTER (WHERE EXISTS (
           SELECT 1 FROM answers a
           WHERE a.person_id = asked.person_id
             AND a.saved_at BETWEEN asked.since AND asked.since + interval '30 days'
       )) AS people_answered,
       count(*) FILTER (WHERE EXISTS (
           SELECT 1 FROM answers first
           JOIN answers later USING (person_id, purpose, text_version)
           WHERE first.person_id = asked.person_id
             AND later.id > first.id
             AND later.answer <> first.answer
             AND first.saved_at >= asked.since
             AND later.saved_at <= asked.since + interval '30 days'
       )) AS people_who_changed
FROM asked
GROUP BY asked.test, asked.test_group;

GRANT SELECT ON test_result TO ask_first_app;
