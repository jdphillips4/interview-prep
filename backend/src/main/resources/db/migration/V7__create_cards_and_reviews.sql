-- Skills the user adds by hand have no quote from the posting.
ALTER TABLE job_skills ALTER COLUMN evidence DROP NOT NULL;

CREATE TABLE cards (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    skill_id          BIGINT        NOT NULL REFERENCES skills (id),
    -- Null means shared with everyone. Otherwise only the owner may see it.
    owner_id          BIGINT        REFERENCES users (id) ON DELETE CASCADE,
    question          VARCHAR(500)  NOT NULL,
    answer            VARCHAR(2000) NOT NULL,
    difficulty        VARCHAR(20)   NOT NULL CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    status            VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'FLAGGED', 'RETIRED')),
    -- Which prompt and model wrote the card. Null means a person did.
    generator_version VARCHAR(100),
    created_at        TIMESTAMPTZ   NOT NULL
);

-- The same question can't be added twice for a skill. Shared cards count as owner 0.
CREATE UNIQUE INDEX uq_cards_question ON cards (skill_id, COALESCE(owner_id, 0), md5(lower(question)));

-- A user's deck, with where they are in learning each card. Milestone 6 starts using the schedule.
CREATE TABLE user_cards (
    user_id       BIGINT           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    card_id       BIGINT           NOT NULL REFERENCES cards (id) ON DELETE CASCADE,
    ease          DOUBLE PRECISION NOT NULL DEFAULT 2.5,
    interval_days INTEGER          NOT NULL DEFAULT 0,
    repetitions   INTEGER          NOT NULL DEFAULT 0,
    due_at        TIMESTAMPTZ      NOT NULL,
    PRIMARY KEY (user_id, card_id)
);

CREATE INDEX ix_user_cards_user_id_due_at ON user_cards (user_id, due_at);

-- The browser makes the id, so sending the same review twice saves it once.
CREATE TABLE reviews (
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    id          UUID        NOT NULL,
    card_id     BIGINT      NOT NULL REFERENCES cards (id) ON DELETE CASCADE,
    rating      VARCHAR(10) NOT NULL CHECK (rating IN ('AGAIN', 'HARD', 'GOOD', 'EASY')),
    reviewed_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, id)
);

CREATE INDEX ix_reviews_user_id_card_id ON reviews (user_id, card_id, reviewed_at);
