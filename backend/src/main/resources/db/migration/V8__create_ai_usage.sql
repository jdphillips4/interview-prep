-- How much AI work each user has started per day (UTC). Kept apart from jobs, so deleting a job
-- doesn't give the user another one.
CREATE TABLE ai_usage (
    user_id  BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    used_on  DATE        NOT NULL,
    kind     VARCHAR(20) NOT NULL CHECK (kind IN ('JOB', 'RETRY', 'CARDS')),
    used     INTEGER     NOT NULL,
    PRIMARY KEY (user_id, used_on, kind)
);
