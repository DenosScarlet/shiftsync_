package com.denos.shiftsync.dto;

import com.denos.shiftsync.entity.RecurrenceFrequency;
import com.denos.shiftsync.entity.RecurringRule;
import com.denos.shiftsync.service.RecurrenceExpander;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

public record RecurrenceResponse(
        RecurrenceFrequency frequency,
        int interval,
        Set<DayOfWeek> byDay,
        LocalDate untilDate,
        Integer occurrences
) {
    public static RecurrenceResponse from(RecurringRule rule) {
        return new RecurrenceResponse(
                rule.getFrequency(),
                rule.getIntervalCount(),
                RecurrenceExpander.parseByDay(rule.getByDay()),
                rule.getUntilDate(),
                rule.getOccurrences());
    }
}
