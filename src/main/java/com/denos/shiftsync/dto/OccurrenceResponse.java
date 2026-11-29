package com.denos.shiftsync.dto;

import java.time.Instant;

/** Одно конкретное вхождение записи в календаре (для повторяющихся — одно из многих). */
public record OccurrenceResponse(
        Long entryId,
        Long userId,
        String displayName,
        String title,
        Instant startsAt,
        Instant endsAt,
        boolean busy,
        boolean recurring,
        Integer version
) {
}
