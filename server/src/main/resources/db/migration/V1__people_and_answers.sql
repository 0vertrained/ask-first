-- People of the demo. All of them are made up.
CREATE TABLE person (
    id          text PRIMARY KEY,
    name        text NOT NULL,
    home        text NOT NULL,
    region      text NOT NULL CHECK (region IN ('EU', 'UK', 'CALIFORNIA', 'ELSEWHERE')),
    kind        text NOT NULL CHECK (kind IN ('ADULT', 'CHILD')),
    language    text NOT NULL,
    -- The place in the demo's list. "Start over" makes a copy of somebody, and copies have none.
    demo_place  integer UNIQUE
);

-- Stands in for a real sign in. The token is in a cookie and names the person.
CREATE TABLE demo_session (
    token      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    person_id  text NOT NULL REFERENCES person (id)
);

-- Every answer ever given. Rows are only added. The newest row for a purpose is the one that counts.
CREATE TABLE answer (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    person_id      text NOT NULL REFERENCES person (id),
    purpose        text NOT NULL CHECK (purpose IN ('ADS', 'MEASUREMENT')),
    answer         text NOT NULL CHECK (answer IN ('YES', 'NO')),
    came_from      text NOT NULL CHECK (came_from IN ('PERSON', 'BROWSER_SIGNAL')),
    text_version   integer NOT NULL,
    language       text NOT NULL,
    region         text NOT NULL,
    test_group     text NOT NULL,
    client         text NOT NULL CHECK (length(client) BETWEEN 1 AND 40),
    submission_id  uuid NOT NULL,
    saved_at       timestamptz NOT NULL DEFAULT now(),
    -- The same submission can arrive twice, for example after a lost connection. It counts once.
    UNIQUE (submission_id, purpose)
);

CREATE INDEX answer_newest ON answer (person_id, purpose, id DESC);

-- The server signs in to the database as ask_first_app. That user can add answers and read them.
-- It has no right to change or delete one, so no bug in the server can rewrite the record.
GRANT SELECT, INSERT ON person, demo_session, answer TO ask_first_app;

INSERT INTO person (id, name, home, region, kind, language, demo_place) VALUES
    ('owen',   'Owen',   'London',      'UK',         'ADULT', 'en', 1),
    ('carmen', 'Carmen', 'Los Angeles', 'CALIFORNIA', 'ADULT', 'en', 2),
    ('theo',   'Theo',   'Los Angeles', 'CALIFORNIA', 'CHILD', 'en', 3),
    ('sam',    'Sam',    'Austin',      'ELSEWHERE',  'ADULT', 'en', 4),
    ('anna',   'Anna',   'Berlin',      'EU',         'ADULT', 'de', 5),
    ('lucia',  'Lucía',  'Madrid',      'EU',         'ADULT', 'es', 6);
