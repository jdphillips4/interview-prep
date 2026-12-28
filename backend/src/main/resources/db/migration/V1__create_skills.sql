-- Skills are shared by all users, so there is no user_id here.
CREATE TABLE skills (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    canonical_name VARCHAR(100) NOT NULL,
    category       VARCHAR(50)  NOT NULL,
    CONSTRAINT uq_skills_canonical_name UNIQUE (canonical_name)
);
