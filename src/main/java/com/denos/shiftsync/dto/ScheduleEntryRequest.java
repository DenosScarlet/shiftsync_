package com.denos.shiftsync.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * Создание и изменение записи расписания.
 * busy — занят (по умолчанию true); groupId — только для этой группы (null — видна во всех группах);
 * recurrence — правило повторения (null — запись не повторяется);
 * version — обязательна при изменении: версия записи, которую пользователь видел последней.
 */
public record ScheduleEntryRequest(
        @Size(max = 200) String title,
        @NotNull Instant startsAt,
        @NotNull Instant endsAt,
        Boolean busy,
        Long entryTypeId,
        Long groupId,
        @Valid RecurrenceRequest recurrence,
        Integer version
) {
}
