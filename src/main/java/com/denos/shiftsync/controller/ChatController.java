package com.denos.shiftsync.controller;

import com.denos.shiftsync.dto.ChatMessageResponse;
import com.denos.shiftsync.dto.MarkReadRequest;
import com.denos.shiftsync.dto.UnreadResponse;
import com.denos.shiftsync.security.CurrentUser;
import com.denos.shiftsync.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** REST-часть чата: история и отметки «прочитано». Отправка сообщений идёт через WebSocket. */
@RestController
@RequestMapping("/api/groups/{groupId}/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    /** Сообщения от новых к старым; before — id сообщения, старше которого нужна следующая страница. */
    @GetMapping("/messages")
    public List<ChatMessageResponse> history(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId,
                                             @RequestParam(required = false) Long before,
                                             @RequestParam(defaultValue = "50") int limit) {
        return chatService.history(groupId, CurrentUser.id(jwt), before, limit);
    }

    @PostMapping("/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId,
                         @Valid @RequestBody MarkReadRequest request) {
        chatService.markRead(groupId, CurrentUser.id(jwt), request.lastMessageId());
    }

    @GetMapping("/unread")
    public UnreadResponse unread(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId) {
        return new UnreadResponse(chatService.unreadCount(groupId, CurrentUser.id(jwt)));
    }
}
