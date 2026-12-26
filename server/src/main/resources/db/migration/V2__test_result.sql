-- The question the test asks: which way of asking leads to fewer people changing their mind?
-- It does not count who says yes more often. A screen that talks people into a yes would win that.
CREATE VIEW test_result AS
WITH first_answer AS (
    SELECT DISTINCT ON (person_id, purpose) person_id, purpose, answer, test_group, saved_at
    FROM answer
    WHERE came_from = 'PERSON'
    ORDER BY person_id, purpose, id
)
SELECT f.test_group,
       count(*) AS answers,
       count(*) FILTER (WHERE EXISTS (
           SELECT 1 FROM answer later
           WHERE later.person_id = f.person_id
             AND later.purpose = f.purpose
             AND later.came_from = 'PERSON'
             AND later.answer <> f.answer
             AND later.saved_at <= f.saved_at + interval '30 days'
       )) AS changed_within_30_days
FROM first_answer f
GROUP BY f.test_group;

GRANT SELECT ON test_result TO ask_first_app;
