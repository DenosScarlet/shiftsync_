package com.denos.shiftsync.dto;

/** Ответ на вход/регистрацию/обновление: пара токенов. expiresIn — срок access-токена в секундах. */
public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {
}
