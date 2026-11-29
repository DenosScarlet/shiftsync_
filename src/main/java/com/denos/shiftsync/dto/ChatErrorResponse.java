package com.denos.shiftsync.dto;

/** Ошибка, отправляемая клиенту по WebSocket в очередь /user/queue/errors. */
public record ChatErrorResponse(int status, String message) {
}
