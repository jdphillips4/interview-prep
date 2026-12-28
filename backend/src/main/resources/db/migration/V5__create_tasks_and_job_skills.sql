-- The background queue. A row is one piece of work for the worker.
CREATE TABLE tasks (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type            VARCHAR(50)  NOT NULL,
    -- Ids only. Job and resume text never goes in here.
    payload         JSONB        NOT NULL,
    -- Names the work, so adding the same work twice does nothing.
    idempotency_key VARCHAR(200) NOT NULL,
    status          VARCHAR(20)  NOT NULL CHECK (status IN ('PENDING', 'RUNNING', 'DONE', 'FAILED')),
    attempts        INTEGER      NOT NULL DEFAULT 0,
    run_after       TIMESTAMPTZ  NOT NULL,
    locked_until    TIMESTAMPTZ,
    last_error      VARCHAR(100),
    created_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_tasks_idempotency_key UNIQUE (idempotency_key)
);

CREATE INDEX ix_tasks_status_run_after ON tasks (status, run_after);

-- Jobs saved before this migration were never processed. FAILED gives them a retry button.
ALTER TABLE job_postings
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'FAILED'
        CHECK (status IN ('PROCESSING', 'NEEDS_REVIEW', 'READY', 'FAILED'));
ALTER TABLE job_postings ALTER COLUMN status DROP DEFAULT;

-- The AI adds skills it finds, and those names come from someone's private posting.
-- Only verified skills are listed for everyone.
ALTER TABLE skills ADD COLUMN verified BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE skills SET verified = TRUE;
-- "Java" and "java" are the same skill.
CREATE UNIQUE INDEX uq_skills_name_ignoring_case ON skills (lower(canonical_name));

CREATE TABLE skill_aliases (
    alias    VARCHAR(100) PRIMARY KEY CHECK (alias = lower(alias)),
    skill_id BIGINT NOT NULL REFERENCES skills (id) ON DELETE CASCADE
);

-- The primary key means a job can't list the same skill twice.
CREATE TABLE job_skills (
    job_id     BIGINT       NOT NULL REFERENCES job_postings (id) ON DELETE CASCADE,
    skill_id   BIGINT       NOT NULL REFERENCES skills (id),
    importance VARCHAR(20)  NOT NULL CHECK (importance IN ('REQUIRED', 'NICE_TO_HAVE')),
    evidence   VARCHAR(300) NOT NULL,
    PRIMARY KEY (job_id, skill_id)
);
