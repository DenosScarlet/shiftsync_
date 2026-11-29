package com.denos.shiftsync.service;

import com.denos.shiftsync.config.JwtProperties;
import com.denos.shiftsync.dto.LoginRequest;
import com.denos.shiftsync.dto.RegisterRequest;
import com.denos.shiftsync.dto.TokenResponse;
import com.denos.shiftsync.entity.RefreshToken;
import com.denos.shiftsync.entity.User;
import com.denos.shiftsync.exception.ApiException;
import com.denos.shiftsync.repository.RefreshTokenRepository;
import com.denos.shiftsync.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties props;

    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public TokenResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Пароль слишком длинный");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Пользователь с таким email уже существует");
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        if (request.timezone() != null && !request.timezone().isBlank()) {
            user.setTimezone(parseTimezone(request.timezone()));
        }
        userRepository.save(user);

        return issueTokens(user);
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        // Одно и то же сообщение для «нет такого email» и «неверный пароль»
        User user = userRepository.findByEmail(normalize(request.email()))
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Неверный email или пароль"));
        return issueTokens(user);
    }

    /** Обмен refresh-токена на новую пару токенов; старый refresh-токен отзывается (ротация). */
    @Transactional
    public TokenResponse refresh(String rawRefreshToken) {
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash(rawRefreshToken))
                .orElseThrow(this::invalidRefreshToken);

        Instant now = Instant.now();
        if (stored.getRevokedAt() != null || stored.getExpiresAt().isBefore(now)) {
            throw invalidRefreshToken();
        }

        stored.setRevokedAt(now);
        return issueTokens(stored.getUser());
    }

    /** Выход: отзываем переданный refresh-токен (повторный вызов безопасен). */
    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenRepository.findByTokenHash(hash(rawRefreshToken))
                .filter(t -> t.getRevokedAt() == null)
                .ifPresent(t -> t.setRevokedAt(Instant.now()));
    }

    private TokenResponse issueTokens(User user) {
        String accessToken = jwtService.createAccessToken(user);

        byte[] random = new byte[32];
        secureRandom.nextBytes(random);
        String rawRefreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(random);

        RefreshToken entity = new RefreshToken();
        entity.setUser(user);
        entity.setTokenHash(hash(rawRefreshToken));
        entity.setExpiresAt(Instant.now().plus(props.refreshTokenTtl()));
        refreshTokenRepository.save(entity);

        return new TokenResponse(accessToken, rawRefreshToken, "Bearer", props.accessTokenTtl().toSeconds());
    }

    private ApiException invalidRefreshToken() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Недействительный refresh-токен");
    }

    /** Проверяет, что часовой пояс существует (формат IANA), и возвращает его каноническое имя. */
    private static String parseTimezone(String value) {
        try {
            return ZoneId.of(value.trim()).getId();
        } catch (DateTimeException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Неизвестный часовой пояс");
        }
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase();
    }

    private static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
