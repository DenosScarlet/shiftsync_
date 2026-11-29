package com.denos.shiftsync.security;

import org.springframework.security.oauth2.jwt.Jwt;

/** Вспомогательный класс: id текущего пользователя из access-токена (claim sub). */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
