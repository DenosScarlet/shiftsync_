-- V4: совместные встречи, варианты времени, участники и голосование

-- Состояние встречи: DRAFT -> VOTING -> CONFIRMED / CANCELLED.
-- version — для оптимистичной блокировки при смене статуса.
CREATE TABLE meetups
(
    id                  BIGSERIAL PRIMARY KEY,
    group_id            BIGINT       NOT NULL REFERENCES groups (id) ON DELETE CASCADE,
    created_by          BIGINT       NOT NULL REFERENCES users (id),
    title               VARCHAR(200) NOT NULL,
    description         TEXT,
    location            VARCHAR(255),
    status              VARCHAR(20)  NOT NULL DEFAULT 'VOTING',
    confirmed_option_id BIGINT,
    version             INTEGER      NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_meetups_status CHECK (status IN ('DRAFT', 'VOTING', 'CONFIRMED', 'CANCELLED'))
);

CREATE INDEX idx_meetups_group ON meetups (group_id, created_at DESC);

-- Предлагаемые варианты времени встречи
CREATE TABLE meetup_time_options
(
    id        BIGSERIAL PRIMARY KEY,
    meetup_id BIGINT      NOT NULL REFERENCES meetups (id) ON DELETE CASCADE,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at   TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_options_time CHECK (ends_at > starts_at),
    CONSTRAINT uq_options UNIQUE (meetup_id, starts_at, ends_at)
);

-- Выбранный вариант (внешний ключ добавляем после создания таблицы вариантов)
ALTER TABLE meetups
    ADD CONSTRAINT fk_meetups_confirmed_option
        FOREIGN KEY (confirmed_option_id) REFERENCES meetup_time_options (id) ON DELETE SET NULL;

CREATE TABLE meetup_participants
(
    id              BIGSERIAL PRIMARY KEY,
    meetup_id       BIGINT      NOT NULL REFERENCES meetups (id) ON DELETE CASCADE,
    user_id         BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    response_status VARCHAR(20) NOT NULL DEFAULT 'INVITED',
    responded_at    TIMESTAMPTZ,
    version         INTEGER     NOT NULL DEFAULT 0,
    CONSTRAINT uq_participants UNIQUE (meetup_id, user_id),
    CONSTRAINT chk_participants_status CHECK (response_status IN ('INVITED', 'ACCEPTED', 'DECLINED', 'MAYBE'))
);

CREATE INDEX idx_participants_user ON meetup_participants (user_id);

-- Голос пользователя за вариант времени; один голос на пару (вариант, пользователь)
CREATE TABLE meetup_votes
(
    id         BIGSERIAL PRIMARY KEY,
    option_id  BIGINT      NOT NULL REFERENCES meetup_time_options (id) ON DELETE CASCADE,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    vote       VARCHAR(10) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_votes UNIQUE (option_id, user_id),
    CONSTRAINT chk_votes_value CHECK (vote IN ('YES', 'NO', 'MAYBE'))
);

CREATE INDEX idx_votes_user ON meetup_votes (user_id);
