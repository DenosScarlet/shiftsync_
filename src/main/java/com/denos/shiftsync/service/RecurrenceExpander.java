package com.denos.shiftsync.service;

import com.denos.shiftsync.entity.RecurrenceFrequency;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Вычисляет вхождения повторяющейся записи в заданный период.
 * Даты считаются в часовом поясе владельца записи, поэтому «каждый день в 9:00»
 * остаётся 9:00 по местному времени и при переходе на летнее/зимнее время.
 */
public final class RecurrenceExpander {

    /** Защита от бесконечных циклов и слишком «далёких» правил. */
    private static final int MAX_ITERATIONS = 20_000;

    private RecurrenceExpander() {
    }

    /** Обычная (неповторяющаяся) запись: один промежуток, если он пересекается с периодом. */
    public static List<TimeInterval> single(Instant startsAt, Instant endsAt, Instant from, Instant to) {
        if (startsAt.isBefore(to) && endsAt.isAfter(from)) {
            return List.of(new TimeInterval(startsAt, endsAt));
        }
        return List.of();
    }

    /**
     * Вхождения повторяющейся записи, пересекающиеся с периодом [from, to).
     *
     * @param startsAt       начало первого вхождения
     * @param endsAt         конец первого вхождения (задаёт длительность)
     * @param byDay          дни недели для WEEKLY (пусто — день недели первого вхождения)
     * @param until          последняя дата включительно (может быть null)
     * @param maxOccurrences общее число вхождений, включая первое (может быть null)
     */
    public static List<TimeInterval> expand(Instant startsAt, Instant endsAt, ZoneId zone,
                                            RecurrenceFrequency frequency, int interval, Set<DayOfWeek> byDay,
                                            LocalDate until, Integer maxOccurrences,
                                            Instant from, Instant to) {
        if (interval < 1) {
            throw new IllegalArgumentException("interval должен быть не меньше 1");
        }
        ZonedDateTime first = startsAt.atZone(zone);
        LocalDate startDate = first.toLocalDate();
        LocalTime startTime = first.toLocalTime();
        Duration duration = Duration.between(startsAt, endsAt);

        List<DayOfWeek> weekDays = (byDay == null || byDay.isEmpty())
                ? List.of(startDate.getDayOfWeek())
                : byDay.stream().sorted().toList();
        LocalDate weekStart = startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        List<TimeInterval> result = new ArrayList<>();
        int produced = 0;

        for (long n = 0; n < MAX_ITERATIONS; n++) {
            LocalDate date = switch (frequency) {
                case DAILY -> startDate.plusDays(n * interval);
                // plusMonths «прижимает» 31-е к последнему дню короткого месяца
                case MONTHLY -> startDate.plusMonths(n * interval);
                case WEEKLY -> weekStart
                        .plusWeeks((n / weekDays.size()) * interval)
                        .plusDays(weekDays.get((int) (n % weekDays.size())).getValue() - 1L);
            };

            if (date.isBefore(startDate)) {
                continue; // дни первой недели до даты начала
            }
            if (until != null && date.isAfter(until)) {
                break;
            }
            produced++;
            if (maxOccurrences != null && produced > maxOccurrences) {
                break;
            }

            Instant start = ZonedDateTime.of(date, startTime, zone).toInstant();
            if (!start.isBefore(to)) {
                break; // даты возрастают, дальше только позже периода
            }
            Instant end = start.plus(duration);
            if (end.isAfter(from)) {
                result.add(new TimeInterval(start, end));
            }
        }
        return result;
    }

    /** Дни недели → строка вида 'MON,WED,FRI' (для колонки by_day). */
    public static String formatByDay(Set<DayOfWeek> days) {
        if (days == null || days.isEmpty()) {
            return null;
        }
        return days.stream().sorted().map(RecurrenceExpander::code).collect(Collectors.joining(","));
    }

    /** Строка 'MON,WED,FRI' → набор дней недели. */
    public static Set<DayOfWeek> parseByDay(String value) {
        Set<DayOfWeek> result = EnumSet.noneOf(DayOfWeek.class);
        if (value == null || value.isBlank()) {
            return result;
        }
        for (String part : value.split(",")) {
            String trimmed = part.trim();
            Arrays.stream(DayOfWeek.values())
                    .filter(d -> code(d).equals(trimmed))
                    .findFirst()
                    .ifPresent(result::add);
        }
        return result;
    }

    private static String code(DayOfWeek day) {
        return day.name().substring(0, 3);
    }
}
