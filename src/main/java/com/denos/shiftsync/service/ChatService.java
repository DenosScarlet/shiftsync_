package com.denos.shiftsync.service;

import com.denos.shiftsync.dto.ChatMessageResponse;
import com.denos.shiftsync.entity.ChatMessage;
import com.denos.shiftsync.entity.GroupMember;
import com.denos.shiftsync.exception.ApiException;
import com.denos.shiftsync.repository.ChatMessageRepository;
import com.denos.shiftsync.repository.ChatReadStatusRepository;
import com.denos.shiftsync.repository.GroupMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Логика чата. Одним и тем же сервисом пользуются REST-контроллер (история, «прочитано»)
 * и WebSocket-контроллер (отправка), поэтому проверка членства в группе написана один раз.
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    private static final int MAX_LENGTH = 4000;
    private static final int MAX_PAGE_SIZE = 100;

    private final ChatMessageRepository messageRepository;
    private final ChatReadStatusRepository readStatusRepository;
    private final GroupMemberRepository memberRepository;

    @Transactional
    public ChatMessageResponse sendMessage(Long groupId, Long userId, String content) {
        String text = content == null ? "" : content.strip();
        if (text.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Сообщение не может быть пустым");
        }
        if (text.length() > MAX_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Сообщение длиннее " + MAX_LENGTH + " символов");
        }

        GroupMember me = memberRepository.findByGroupIdAndUserId(groupId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Вы не участник этой группы"));

        ChatMessage message = new ChatMessage();
        message.setGroup(me.getGroup());
        message.setSender(me.getUser());
        message.setContent(text);
        messageRepository.saveAndFlush(message);

        return ChatMessageResponse.from(message);
    }

    /**
     * История чата от новых к старым. Без параметра before возвращает последние сообщения;
     * с before — сообщения с id меньше указанного (подгрузка при прокрутке вверх).
     */
    @Transactional(readOnly = true)
    public List<ChatMessageResponse> history(Long groupId, Long userId, Long beforeId, int limit) {
        requireMember(groupId, userId);
        if (limit < 1 || limit > MAX_PAGE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "limit должен быть от 1 до " + MAX_PAGE_SIZE);
        }
        PageRequest page = PageRequest.of(0, limit);
        List<ChatMessage> messages = beforeId == null
                ? messageRepository.findLatest(groupId, page)
                : messageRepository.findBefore(groupId, beforeId, page);
        return messages.stream().map(ChatMessageResponse::from).toList();
    }

    @Transactional
    public void markRead(Long groupId, Long userId, Long lastMessageId) {
        requireMember(groupId, userId);
        if (!messageRepository.existsByIdAndGroupId(lastMessageId, groupId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Сообщение не найдено в этой группе");
        }
        readStatusRepository.markRead(groupId, userId, lastMessageId);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long groupId, Long userId) {
        requireMember(groupId, userId);
        Long lastRead = readStatusRepository.findLastReadMessageId(groupId, userId);
        return messageRepository.countUnread(groupId, lastRead == null ? 0L : lastRead, userId);
    }

    private void requireMember(Long groupId, Long userId) {
        if (!memberRepository.existsByGroupIdAndUserId(groupId, userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Вы не участник этой группы");
        }
    }
}
