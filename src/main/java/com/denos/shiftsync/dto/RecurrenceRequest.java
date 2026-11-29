package com.denos.shiftsync.dto;

import com.denos.shiftsync.entity.RecurrenceFrequency;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/**
 * Правило повторения.
 * interval — шаг (2 = «через одну неделю/день/месяц»), по умолчанию 1;
 * byDay — дни недели, только для WEEKLY;
 * untilDate — последняя дата включительно; occurrences — общее число вхождений, включая первое.
 */
public record RecurrenceRequest(
        @NotNull RecurrenceFrequency frequency,
        @Min(1) @Max(365) Integer interval,
        Set<DayOfWeek> byDay,
        LocalDate untilDate,
        @Min(1) @Max(1000) Integer occurrences
) {
}
