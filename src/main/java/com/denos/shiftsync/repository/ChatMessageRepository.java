package com.denos.shiftsync.repository;

import com.denos.shiftsync.entity.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    /** Последние сообщения группы (от новых к старым). */
    @Query("""
            select m from ChatMessage m
            join fetch m.sender
            where m.group.id = :groupId and m.deleted = false
            order by m.id desc
            """)
    List<ChatMessage> findLatest(@Param("groupId") Long groupId, Pageable pageable);

    /** Сообщения старше указанного (для подгрузки истории при прокрутке вверх). */
    @Query("""
            select m from ChatMessage m
            join fetch m.sender
            where m.group.id = :groupId and m.id < :beforeId and m.deleted = false
            order by m.id desc
            """)
    List<ChatMessage> findBefore(@Param("groupId") Long groupId,
                                 @Param("beforeId") Long beforeId,
                                 Pageable pageable);

    boolean existsByIdAndGroupId(Long id, Long groupId);

    /** Непрочитанные: чужие сообщения новее последнего прочитанного. */
    @Query("""
            select count(m) from ChatMessage m
            where m.group.id = :groupId and m.id > :afterId
              and m.sender.id <> :userId and m.deleted = false
            """)
    long countUnread(@Param("groupId") Long groupId,
                     @Param("afterId") Long afterId,
                     @Param("userId") Long userId);
}
