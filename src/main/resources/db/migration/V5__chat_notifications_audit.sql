-- V5: групповой чат, уведомления, журнал аудита

-- Сообщения чата. Удаление «мягкое» (is_deleted), строки физически остаются.
CREATE TABLE chat_messages
(
    id         BIGSERIAL PRIMARY KEY,
    group_id   BIGINT      NOT NULL REFERENCES groups (id) ON DELETE CASCADE,
    sender_id  BIGINT      NOT NULL REFERENCES users (id),
    content    TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    edited_at  TIMESTAMPTZ,
    is_deleted BOOLEAN     NOT NULL DEFAULT FALSE,
    CONSTRAINT chk_chat_content CHECK (char_length(content) BETWEEN 1 AND 4000)
);

-- Главный запрос чата: «последние сообщения группы»
CREATE INDEX idx_chat_messages_group_time ON chat_messages (group_id, created_at DESC);

-- Отметка «прочитано до сообщения N». Составной первичный ключ (в JPA — @EmbeddedId).
CREATE TABLE chat_read_status
(
    group_id             BIGINT      NOT NULL REFERENCES groups (id) ON DELETE CASCADE,
    user_id              BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    last_read_message_id BIGINT      REFERENCES chat_messages (id) ON DELETE SET NULL,
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (group_id, user_id)
);

-- Уведомления пользователю. ref_type/ref_id — на что ссылается (GROUP, MEETUP, INVITATION, ...)
CREATE TABLE notifications
(
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       VARCHAR(40)  NOT NULL,
    title      VARCHAR(200) NOT NULL,
    body       TEXT,
    ref_type   VARCHAR(30),
    ref_id     BIGINT,
    is_read    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_notifications_user ON notifications (user_id, is_read, created_at DESC);

-- Журнал изменений: кто, что и когда поменял. Записи пользователя/группы не удаляем при их удалении.
CREATE TABLE audit_log
(
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT      REFERENCES users (id) ON DELETE SET NULL,
    group_id    BIGINT      REFERENCES groups (id) ON DELETE SET NULL,
    action      VARCHAR(50) NOT NULL,
    entity_type VARCHAR(50),
    entity_id   BIGINT,
    details     TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_entity ON audit_log (entity_type, entity_id);
CREATE INDEX idx_audit_user ON audit_log (user_id, created_at DESC);
