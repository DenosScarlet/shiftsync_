package com.denos.shiftsync.service;

import com.denos.shiftsync.entity.RecurrenceFrequency;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RecurrenceExpanderTest {

    private static final ZoneId MSK = ZoneId.of("Europe/Moscow");

    private static Instant t(String value) {
        return Instant.parse(value);
    }

    @Test
    void dailyWithOccurrenceLimit() {
        // 2026-12-01 09:00 MSK = 06:00Z, длительность 1 час
        List<TimeInterval> r = RecurrenceExpander.expand(
                t("2026-12-01T06:00:00Z"), t("2026-12-01T07:00:00Z"), MSK,
                RecurrenceFrequency.DAILY, 1, Set.of(), null, 3,
                t("2026-12-01T00:00:00Z"), t("2026-12-31T00:00:00Z"));
        assertEquals(3, r.size());
        assertEquals(t("2026-12-03T06:00:00Z"), r.get(2).start());
    }

    @Test
    void untilDateIsInclusive() {
        List<TimeInterval> r = RecurrenceExpander.expand(
                t("2026-12-01T06:00:00Z"), t("2026-12-01T07:00:00Z"), MSK,
                RecurrenceFrequency.DAILY, 1, Set.of(), LocalDate.of(2026, 12, 3), null,
                t("2026-12-01T00:00:00Z"), t("2026-12-31T00:00:00Z"));
        assertEquals(3, r.size());
    }

    @Test
    void occurrenceLimitIsCountedFromTheFirstOccurrence() {
        // всего 5 вхождений (1–5 декабря); период начинается 4 декабря
        List<TimeInterval> r = RecurrenceExpander.expand(
                t("2026-12-01T06:00:00Z"), t("2026-12-01T07:00:00Z"), MSK,
                RecurrenceFrequency.DAILY, 1, Set.of(), null, 5,
                t("2026-12-04T00:00:00Z"), t("2026-12-10T00:00:00Z"));
        assertEquals(2, r.size());
        assertEquals(t("2026-12-04T06:00:00Z"), r.get(0).start());
        assertEquals(t("2026-12-05T06:00:00Z"), r.get(1).start());
    }

    @Test
    void weeklyOnMondayWednesdayFriday() {
        // понедельник 2026-12-07, 10:00 MSK = 07:00Z
        List<TimeInterval> r = RecurrenceExpander.expand(
                t("2026-12-07T07:00:00Z"), t("2026-12-07T09:00:00Z"), MSK,
                RecurrenceFrequency.WEEKLY, 1,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), null, null,
                t("2026-12-07T00:00:00Z"), t("2026-12-14T00:00:00Z"));
        assertEquals(3, r.size());
        assertEquals(t("2026-12-07T07:00:00Z"), r.get(0).start());
        assertEquals(t("2026-12-09T07:00:00Z"), r.get(1).start());
        assertEquals(t("2026-12-11T07:00:00Z"), r.get(2).start());
    }

    @Test
    void weeklyEveryTwoWeeksUsesStartDayOfWeekByDefault() {
        List<TimeInterval> r = RecurrenceExpander.expand(
                t("2026-12-07T07:00:00Z"), t("2026-12-07T08:00:00Z"), MSK,
                RecurrenceFrequency.WEEKLY, 2, Set.of(), null, null,
                t("2026-12-01T00:00:00Z"), t("2027-01-10T00:00:00Z"));
        assertEquals(3, r.size());
        assertEquals(t("2026-12-21T07:00:00Z"), r.get(1).start());
        assertEquals(t("2027-01-04T07:00:00Z"), r.get(2).start());
    }

    @Test
    void weeklySkipsDaysBeforeTheStartDateInTheFirstWeek() {
        // начало в среду 2026-12-09; понедельник 7 декабря пропускается
        List<TimeInterval> r = RecurrenceExpander.expand(
                t("2026-12-09T07:00:00Z"), t("2026-12-09T08:00:00Z"), MSK,
                RecurrenceFrequency.WEEKLY, 1, Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), null, null,
                t("2026-12-01T00:00:00Z"), t("2026-12-22T00:00:00Z"));
        assertEquals(4, r.size());
        assertEquals(t("2026-12-09T07:00:00Z"), r.get(0).start());
        assertEquals(t("2026-12-14T07:00:00Z"), r.get(1).start());
    }

    @Test
    void monthlyClampsToTheLastDayOfShortMonths() {
        // 31 января 2027, 10:00 MSK
        List<TimeInterval> r = RecurrenceExpander.expand(
                t("2027-01-31T07:00:00Z"), t("2027-01-31T08:00:00Z"), MSK,
                RecurrenceFrequency.MONTHLY, 1, Set.of(), null, null,
                t("2027-01-01T00:00:00Z"), t("2027-05-01T00:00:00Z"));
        assertEquals(4, r.size());
        assertEquals(t("2027-02-28T07:00:00Z"), r.get(1).start());
        assertEquals(t("2027-03-31T07:00:00Z"), r.get(2).start());
        assertEquals(t("2027-04-30T07:00:00Z"), r.get(3).start());
    }

    @Test
    void localTimeIsPreservedAcrossDaylightSavingChange() {
        ZoneId berlin = ZoneId.of("Europe/Berlin");
        // 25 марта 2027, 09:00 по Берлину (UTC+1) = 08:00Z; 28 марта переход на летнее время
        List<TimeInterval> r = RecurrenceExpander.expand(
                t("2027-03-25T08:00:00Z"), t("2027-03-25T09:00:00Z"), berlin,
                RecurrenceFrequency.DAILY, 1, Set.of(), null, null,
                t("2027-03-25T00:00:00Z"), t("2027-04-01T00:00:00Z"));
        assertEquals(t("2027-03-27T08:00:00Z"), r.get(2).start());
        assertEquals(t("2027-03-28T07:00:00Z"), r.get(3).start());
    }

    @Test
    void occurrencePartiallyInsideThePeriodIsIncluded() {
        List<TimeInterval> r = RecurrenceExpander.single(
                t("2026-12-01T10:00:00Z"), t("2026-12-01T12:00:00Z"),
                t("2026-12-01T11:00:00Z"), t("2026-12-02T00:00:00Z"));
        assertEquals(1, r.size());
    }

    @Test
    void byDayIsFormattedAndParsed() {
        String text = RecurrenceExpander.formatByDay(Set.of(DayOfWeek.FRIDAY, DayOfWeek.MONDAY));
        assertEquals("MON,FRI", text);
        assertEquals(Set.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), RecurrenceExpander.parseByDay(text));
    }
}
