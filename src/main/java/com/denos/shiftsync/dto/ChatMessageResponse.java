package com.denos.shiftsync.dto;

import com.denos.shiftsync.entity.ChatMessage;

import java.time.Instant;

public record ChatMessageResponse(
        Long id,
        Long groupId,
        Long senderId,
        String senderName,
        String content,
        Instant createdAt
) {
    /** Вызывать внутри транзакции (группа и отправитель загружаются лениво). */
    public static ChatMessageResponse from(ChatMessage m) {
        return new ChatMessageResponse(
                m.getId(),
                m.getGroup().getId(),
                m.getSender().getId(),
                m.getSender().getDisplayName(),
                m.getContent(),
                m.getCreatedAt());
    }
}
