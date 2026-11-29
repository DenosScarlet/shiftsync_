package com.denos.shiftsync.repository;

import com.denos.shiftsync.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /**
     * Поиск с пессимистичной блокировкой строки (SELECT ... FOR UPDATE):
     * два одновременных запроса с одним и тем же токеном выполнятся строго по очереди,
     * и второй увидит, что токен уже использован.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findByTokenHash(String tokenHash);
}
