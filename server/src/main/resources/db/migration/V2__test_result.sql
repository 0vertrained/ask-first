-- The question the test asks: after which way of asking do fewer people change their mind?
-- It does not count who says yes more often. A screen that talks people into a yes would win that.
--
-- One row for each group:
--   people_shown       saw a question
--   people_answered    gave an answer. If one way of asking scares people off, it shows here
--   people_to_judge    answered at least 30 days ago, so they had the time to change their mind
--   people_changed     gave the opposite answer to the same words within those 30 days
CREATE VIEW test_result AS
WITH answers AS (
    SELECT a.id, a.person_id, a.purpose, a.answer, a.saved_at, t.text_version,
           row_number() OVER (PARTITION BY a.person_id, a.purpose ORDER BY a.id) AS nth
    FROM answer a
    JOIN ticket t ON t.id = a.ticket_id
),
changed AS (
    SELECT DISTINCT first.person_id
    FROM answers first
    JOIN answers later ON later.person_id = first.person_id AND later.purpose = first.purpose
    WHERE first.nth = 1
      AND later.answer <> first.answer
      AND later.text_version = first.text_version
      AND later.saved_at <= first.saved_at + interval '30 days'
),
people AS (
    SELECT t.person_id, t.test_group, min(a.saved_at) AS answered_at
    FROM ticket t
    LEFT JOIN answers a ON a.person_id = t.person_id
    GROUP BY t.person_id, t.test_group
)
SELECT p.test_group,
       count(*) AS people_shown,
       count(p.answered_at) AS people_answered,
       count(*) FILTER (WHERE p.answered_at <= now() - interval '30 days') AS people_to_judge,
       count(*) FILTER (WHERE p.answered_at <= now() - interval '30 days' AND c.person_id IS NOT NULL) AS people_changed
FROM people p
LEFT JOIN changed c USING (person_id)
GROUP BY p.test_group;

GRANT SELECT ON test_result TO ask_first_app;
