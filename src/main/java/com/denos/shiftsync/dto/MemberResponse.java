package com.denos.shiftsync.dto;

import com.denos.shiftsync.entity.GroupRole;

import java.time.Instant;

public record MemberResponse(
        Long userId,
        String displayName,
        GroupRole role,
        Instant joinedAt
) {
}
