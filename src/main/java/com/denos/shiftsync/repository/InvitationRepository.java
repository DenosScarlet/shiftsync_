package com.denos.shiftsync.repository;

import com.denos.shiftsync.entity.Invitation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface InvitationRepository extends JpaRepository<Invitation, Long> {

    /**
     * Пессимистичная блокировка строки приглашения (SELECT ... FOR UPDATE).
     * Пока одна транзакция принимает код, остальные, пытающиеся принять тот же код, ждут;
     * после её завершения они увидят, что код уже использован.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invitation i where i.code = :code")
    Optional<Invitation> findByCodeForUpdate(@Param("code") String code);
}
