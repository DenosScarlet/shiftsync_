package com.denos.shiftsync.dto;

import com.denos.shiftsync.entity.FriendGroup;

import java.time.Instant;

public record GroupResponse(
        Long id,
        String name,
        Long ownerId,
        Instant createdAt
) {
    /** Вызывать внутри транзакции: владелец группы загружается лениво. */
    public static GroupResponse from(FriendGroup group) {
        return new GroupResponse(group.getId(), group.getName(), group.getOwner().getId(), group.getCreatedAt());
    }
}
