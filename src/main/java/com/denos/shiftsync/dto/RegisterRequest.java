package com.denos.shiftsync.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** timezone — необязательный часовой пояс в формате IANA, например Europe/Moscow (фронтенд берёт его из браузера). */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 100) String displayName,
        @Size(max = 50) String timezone
) {
}
