-- V3: расписание — типы занятости, правила повторения, записи расписания

CREATE TABLE entry_types
(
    id    BIGSERIAL PRIMARY KEY,
    code  VARCHAR(30)  NOT NULL UNIQUE,
    name  VARCHAR(100) NOT NULL,
    color VARCHAR(7)   NOT NULL DEFAULT '#6B7280'
);

INSERT INTO entry_types (code, name, color)
VALUES ('WORK', 'Работа', '#4F46E5'),
       ('STUDY', 'Учёба', '#0EA5E9'),
       ('PERSONAL', 'Личное', '#F59E0B'),
       ('OTHER', 'Другое', '#6B7280');

-- Правило повторения хранится одной строкой; отдельные вхождения вычисляются при запросе.
-- by_day — дни недели через запятую, например 'MON,WED,FRI' (для WEEKLY).
CREATE TABLE recurring_rules
(
    id             BIGSERIAL PRIMARY KEY,
    user_id        BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    frequency      VARCHAR(10) NOT NULL,
    interval_count INTEGER     NOT NULL DEFAULT 1,
    by_day         VARCHAR(30),
    until_date     DATE,
    occurrences    INTEGER,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_rules_frequency CHECK (frequency IN ('DAILY', 'WEEKLY', 'MONTHLY')),
    CONSTRAINT chk_rules_interval CHECK (interval_count > 0),
    CONSTRAINT chk_rules_occurrences CHECK (occurrences IS NULL OR occurrences > 0)
);

CREATE INDEX idx_recurring_rules_user ON recurring_rules (user_id);

-- Основная оперативная таблица.
-- group_id = NULL: запись видна во всех группах пользователя; иначе только в указанной группе.
-- Для повторяющейся записи (recurring_rule_id IS NOT NULL) хранится первое вхождение.
-- version — для оптимистичной блокировки (@Version).
CREATE TABLE schedule_entries
(
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    group_id          BIGINT REFERENCES groups (id) ON DELETE CASCADE,
    entry_type_id     BIGINT REFERENCES entry_types (id),
    recurring_rule_id BIGINT      REFERENCES recurring_rules (id) ON DELETE SET NULL,
    title             VARCHAR(200),
    starts_at         TIMESTAMPTZ NOT NULL,
    ends_at           TIMESTAMPTZ NOT NULL,
    is_busy           BOOLEAN     NOT NULL DEFAULT TRUE,
    version           INTEGER     NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_entries_time CHECK (ends_at > starts_at)
);

-- Основной запрос: «занятость пользователя за период»
CREATE INDEX idx_entries_user_time ON schedule_entries (user_id, starts_at, ends_at);
-- Запись, привязанная к конкретной группе
CREATE INDEX idx_entries_group_time ON schedule_entries (group_id, starts_at, ends_at) WHERE group_id IS NOT NULL;
