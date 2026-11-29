-- V2: приглашения в группы и refresh-токены (JWT)

-- Быстрый поиск групп пользователя (UNIQUE (group_id, user_id) покрывает только поиск по группе)
CREATE INDEX idx_group_members_user ON group_members (user_id);

-- Одноразовые коды приглашения. Использованный код: used_at и used_by заполнены.
-- Приём приглашения защищаем пессимистичной блокировкой (SELECT ... FOR UPDATE).
CREATE TABLE invitations
(
    id         BIGSERIAL PRIMARY KEY,
    group_id   BIGINT      NOT NULL REFERENCES groups (id) ON DELETE CASCADE,
    created_by BIGINT      NOT NULL REFERENCES users (id),
    code       VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    used_by    BIGINT REFERENCES users (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_invitations_used CHECK ((used_at IS NULL) = (used_by IS NULL))
);

CREATE INDEX idx_invitations_group ON invitations (group_id);

-- В базе храним только хэш refresh-токена, а не сам токен
CREATE TABLE refresh_tokens
(
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);
