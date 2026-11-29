package com.denos.shiftsync.dto;

import java.time.Instant;
import java.util.List;

public record GroupDetailsResponse(
        Long id,
        String name,
        Long ownerId,
        Instant createdAt,
        List<MemberResponse> members
) {
}
