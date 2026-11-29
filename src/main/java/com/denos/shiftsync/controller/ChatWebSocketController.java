package com.denos.shiftsync.controller;

import com.denos.shiftsync.dto.ChatErrorResponse;
import com.denos.shiftsync.dto.ChatMessageResponse;
import com.denos.shiftsync.dto.SendMessageRequest;
import com.denos.shiftsync.exception.ApiException;
import com.denos.shiftsync.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/** WebSocket-часть чата: приём сообщения от клиента и рассылка его всем участникам группы. */
@Controller
@RequiredArgsConstructor
public class ChatWebSocketController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Клиент шлёт на /app/groups/{groupId}/chat.send. Сначала сообщение сохраняется в БД
     * (внутри транзакции сервиса, с проверкой членства), и только потом рассылается подписчикам
     * уже сохранённая версия — с настоящим id и временем.
     */
    @MessageMapping("/groups/{groupId}/chat.send")
    public void send(@DestinationVariable Long groupId, @Payload SendMessageRequest request, Principal principal) {
        Long userId = Long.valueOf(principal.getName());
        String content = request == null ? null : request.content();

        ChatMessageResponse saved = chatService.sendMessage(groupId, userId, content);
        messagingTemplate.convertAndSend("/topic/groups/" + groupId + "/chat", saved);
    }

    /** Ошибки (не участник, пустое сообщение...) уходят только отправителю в /user/queue/errors. */
    @MessageExceptionHandler(ApiException.class)
    @SendToUser("/queue/errors")
    public ChatErrorResponse handleApiException(ApiException ex) {
        return new ChatErrorResponse(ex.getStatus().value(), ex.getMessage());
    }
}
