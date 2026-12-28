CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    -- Emails are saved in lowercase, so "A@x.com" and "a@x.com" can't both sign up.
    CONSTRAINT ck_users_email_lowercase CHECK (email = lower(email))
);
