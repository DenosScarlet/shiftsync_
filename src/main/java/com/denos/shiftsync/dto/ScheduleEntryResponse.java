package com.denos.shiftsync.dto;

import com.denos.shiftsync.entity.RecurringRule;
import com.denos.shiftsync.entity.ScheduleEntry;

import java.time.Instant;

public record ScheduleEntryResponse(
        Long id,
        Long groupId,
        Long entryTypeId,
        String title,
        Instant startsAt,
        Instant endsAt,
        boolean busy,
        Integer version,
        RecurrenceResponse recurrence
) {
    /** Вызывать внутри транзакции (связи загружаются лениво). */
    public static ScheduleEntryResponse from(ScheduleEntry e) {
        RecurringRule rule = e.getRecurringRule();
        return new ScheduleEntryResponse(
                e.getId(),
                e.getGroup() == null ? null : e.getGroup().getId(),
                e.getEntryType() == null ? null : e.getEntryType().getId(),
                e.getTitle(),
                e.getStartsAt(),
                e.getEndsAt(),
                e.isBusy(),
                e.getVersion(),
                rule == null ? null : RecurrenceResponse.from(rule));
    }
}
