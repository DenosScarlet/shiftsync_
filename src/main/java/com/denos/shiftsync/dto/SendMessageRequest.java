package com.denos.shiftsync.dto;

/** Тело STOMP-сообщения при отправке в чат: {"content": "текст"}. */
public record SendMessageRequest(String content) {
}
