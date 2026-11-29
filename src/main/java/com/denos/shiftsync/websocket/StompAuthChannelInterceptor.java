package com.denos.shiftsync.websocket;

import com.denos.shiftsync.repository.GroupMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Защита STOMP-соединения (входящий канал клиент → сервер):
 * <ul>
 *   <li>CONNECT — проверяем JWT из заголовка Authorization и запоминаем пользователя;</li>
 *   <li>SUBSCRIBE — подписаться на чат группы может только её участник; прочие адреса запрещены;</li>
 *   <li>SEND — только на адреса приложения (/app/...). Прямая отправка в /topic/... запрещена,
 *       иначе можно было бы рассылать сообщения в чужие группы мимо проверок и сохранения в БД.</li>
 * </ul>
 * Токен проверяется один раз при подключении; после его истечения соединение продолжает работать,
 * а при переподключении клиент должен передать новый токен.
 */
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final Pattern GROUP_CHAT_TOPIC = Pattern.compile("^/topic/groups/(\\d{1,18})/chat$");
    private static final String ERRORS_QUEUE = "/user/queue/errors";
    private static final String APP_PREFIX = "/app/";

    private final JwtDecoder jwtDecoder;
    private final GroupMemberRepository memberRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message; // например, heartbeat
        }

        StompCommand command = accessor.getCommand();
        if (StompCommand.CONNECT.equals(command) || StompCommand.STOMP.equals(command)) {
            authenticate(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            authorizeSubscription(accessor);
        } else if (StompCommand.SEND.equals(command)) {
            authorizeSend(accessor);
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new MessagingException("Требуется заголовок Authorization: Bearer <токен>");
        }
        try {
            Jwt jwt = jwtDecoder.decode(header.substring("Bearer ".length()));
            accessor.setUser(new JwtAuthenticationToken(jwt, List.of(), jwt.getSubject()));
        } catch (JwtException e) {
            throw new MessagingException("Недействительный или просроченный токен");
        }
    }

    private void authorizeSubscription(StompHeaderAccessor accessor) {
        Principal user = requireUser(accessor);
        String destination = accessor.getDestination();
        if (destination == null) {
            throw new MessagingException("Не указан адрес подписки");
        }
        if (ERRORS_QUEUE.equals(destination)) {
            return; // личная очередь ошибок
        }

        Matcher matcher = GROUP_CHAT_TOPIC.matcher(destination);
        if (!matcher.matches()) {
            throw new MessagingException("Подписка на этот адрес запрещена");
        }
        long groupId = Long.parseLong(matcher.group(1));
        long userId = Long.parseLong(user.getName());
        if (!memberRepository.existsByGroupIdAndUserId(groupId, userId)) {
            throw new MessagingException("Вы не участник этой группы");
        }
    }

    private void authorizeSend(StompHeaderAccessor accessor) {
        requireUser(accessor);
        String destination = accessor.getDestination();
        if (destination == null || !destination.startsWith(APP_PREFIX)) {
            throw new MessagingException("Отправка по этому адресу запрещена");
        }
    }

    private Principal requireUser(StompHeaderAccessor accessor) {
        Principal user = accessor.getUser();
        if (user == null) {
            throw new MessagingException("Сначала нужно подключиться с токеном");
        }
        return user;
    }
}
