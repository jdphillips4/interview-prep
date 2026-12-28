-- ON DELETE CASCADE: deleting a user also deletes their jobs and resume.
CREATE TABLE job_postings (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title       VARCHAR(200) NOT NULL,
    company     VARCHAR(200) NOT NULL,
    description TEXT         NOT NULL CHECK (length(description) <= 20000),
    created_at  TIMESTAMPTZ  NOT NULL
);

CREATE INDEX ix_job_postings_user_id ON job_postings (user_id);

CREATE TABLE resumes (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    content    TEXT        NOT NULL CHECK (length(content) <= 20000),
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_resumes_user_id UNIQUE (user_id)
);
