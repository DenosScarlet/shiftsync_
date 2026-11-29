-- V6: индекс под постраничную загрузку истории чата.
-- История читается «от новых к старым» по id: WHERE group_id = ? AND id < ? ORDER BY id DESC.
CREATE INDEX idx_chat_messages_group_id ON chat_messages (group_id, id DESC);

-- Прежний индекс по времени больше не используется
DROP INDEX idx_chat_messages_group_time;
