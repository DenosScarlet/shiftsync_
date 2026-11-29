package com.denos.shiftsync.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Отметки «прочитано до сообщения N». Таблица chat_read_status имеет составной ключ
 * (group_id, user_id), поэтому вместо entity используем два коротких SQL-запроса.
 * Методы вызываются внутри транзакции сервиса.
 */
@Repository
public class ChatReadStatusRepository {

    @PersistenceContext
    private EntityManager em;

    /** UPSERT: создаёт отметку или двигает её только вперёд (GREATEST), назад — никогда. */
    public void markRead(Long groupId, Long userId, Long messageId) {
        em.createNativeQuery("""
                        insert into chat_read_status (group_id, user_id, last_read_message_id, updated_at)
                        values (:groupId, :userId, :messageId, now())
                        on conflict (group_id, user_id)
                        do update set
                            last_read_message_id = greatest(
                                coalesce(chat_read_status.last_read_message_id, 0),
                                excluded.last_read_message_id),
                            updated_at = now()
                        """)
                .setParameter("groupId", groupId)
                .setParameter("userId", userId)
                .setParameter("messageId", messageId)
                .executeUpdate();
    }

    /** Id последнего прочитанного сообщения или null, если пользователь ещё ничего не отмечал. */
    public Long findLastReadMessageId(Long groupId, Long userId) {
        List<?> rows = em.createNativeQuery("""
                        select last_read_message_id from chat_read_status
                        where group_id = :groupId and user_id = :userId
                        """)
                .setParameter("groupId", groupId)
                .setParameter("userId", userId)
                .getResultList();
        if (rows.isEmpty() || rows.get(0) == null) {
            return null;
        }
        return ((Number) rows.get(0)).longValue();
    }
}
