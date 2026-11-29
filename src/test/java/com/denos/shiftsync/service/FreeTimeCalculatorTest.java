package com.denos.shiftsync.service;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FreeTimeCalculatorTest {

    private static Instant t(String time) {
        return Instant.parse("2026-12-01T" + time + ":00Z");
    }

    private static TimeInterval iv(String start, String end) {
        return new TimeInterval(t(start), t(end));
    }

    @Test
    void mergeJoinsOverlappingAndTouchingIntervals() {
        List<TimeInterval> merged = FreeTimeCalculator.merge(List.of(
                iv("11:00", "13:00"), iv("10:00", "12:00"), iv("13:00", "14:00"), iv("16:00", "17:00")));
        assertEquals(List.of(iv("10:00", "14:00"), iv("16:00", "17:00")), merged);
    }

    @Test
    void findFreeSubtractsBusyIntervalsFromTheWindow() {
        List<TimeInterval> free = FreeTimeCalculator.findFree(
                List.of(iv("10:00", "12:00"), iv("11:00", "13:00"), iv("18:00", "19:00")),
                List.of(iv("08:00", "22:00")),
                Duration.ofMinutes(60));
        assertEquals(List.of(iv("08:00", "10:00"), iv("13:00", "18:00"), iv("19:00", "22:00")), free);
    }

    @Test
    void shortGapsAreDropped() {
        List<TimeInterval> free = FreeTimeCalculator.findFree(
                List.of(iv("10:00", "12:00"), iv("12:30", "22:00")),
                List.of(iv("08:00", "22:00")),
                Duration.ofMinutes(60));
        assertEquals(List.of(iv("08:00", "10:00")), free);
    }

    @Test
    void wholeWindowIsFreeWhenNobodyIsBusy() {
        List<TimeInterval> free = FreeTimeCalculator.findFree(
                List.of(), List.of(iv("08:00", "22:00")), Duration.ofMinutes(30));
        assertEquals(List.of(iv("08:00", "22:00")), free);
    }

    @Test
    void dailyWindowsCoverEachDayOfThePeriod() {
        List<TimeInterval> windows = FreeTimeCalculator.dailyWindows(
                Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-03T00:00:00Z"),
                ZoneOffset.UTC, 8, 22);
        assertEquals(2, windows.size());
        assertEquals(Instant.parse("2026-12-02T08:00:00Z"), windows.get(1).start());
    }

    @Test
    void dayEndHour24MeansEndOfTheDay() {
        List<TimeInterval> windows = FreeTimeCalculator.dailyWindows(
                Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-02T00:00:00Z"),
                ZoneOffset.UTC, 22, 24);
        assertEquals(1, windows.size());
        assertEquals(Instant.parse("2026-12-02T00:00:00Z"), windows.get(0).end());
    }
}
