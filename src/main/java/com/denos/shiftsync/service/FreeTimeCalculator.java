package com.denos.shiftsync.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Поиск общего свободного времени: объединение занятых промежутков и «вычитание» их из окон. */
public final class FreeTimeCalculator {

    private FreeTimeCalculator() {
    }

    /** Объединяет пересекающиеся и соприкасающиеся промежутки. */
    public static List<TimeInterval> merge(List<TimeInterval> intervals) {
        List<TimeInterval> sorted = new ArrayList<>(intervals);
        sorted.sort(Comparator.comparing(TimeInterval::start));

        List<TimeInterval> merged = new ArrayList<>();
        Instant curStart = null;
        Instant curEnd = null;
        for (TimeInterval i : sorted) {
            if (curStart == null) {
                curStart = i.start();
                curEnd = i.end();
            } else if (!i.start().isAfter(curEnd)) {
                if (i.end().isAfter(curEnd)) {
                    curEnd = i.end();
                }
            } else {
                merged.add(new TimeInterval(curStart, curEnd));
                curStart = i.start();
                curEnd = i.end();
            }
        }
        if (curStart != null) {
            merged.add(new TimeInterval(curStart, curEnd));
        }
        return merged;
    }

    /**
     * Дневные окна [dayStartHour, dayEndHour) для каждой даты периода в заданном часовом поясе,
     * обрезанные по границам периода [from, to). dayEndHour = 24 означает «до конца суток».
     */
    public static List<TimeInterval> dailyWindows(Instant from, Instant to, ZoneId zone,
                                                  int dayStartHour, int dayEndHour) {
        List<TimeInterval> windows = new ArrayList<>();
        LocalDate first = from.atZone(zone).toLocalDate();
        LocalDate last = to.atZone(zone).toLocalDate();
        for (LocalDate d = first; !d.isAfter(last); d = d.plusDays(1)) {
            Instant start = max(from, at(d, dayStartHour, zone));
            Instant end = min(to, at(d, dayEndHour, zone));
            if (start.isBefore(end)) {
                windows.add(new TimeInterval(start, end));
            }
        }
        return windows;
    }

    /** Свободные промежутки внутри окон: всё, что не занято, не короче minDuration. */
    public static List<TimeInterval> findFree(List<TimeInterval> busy, List<TimeInterval> windows,
                                              Duration minDuration) {
        List<TimeInterval> mergedBusy = merge(busy);
        List<TimeInterval> free = new ArrayList<>();

        for (TimeInterval window : windows) {
            Instant cursor = window.start();
            for (TimeInterval b : mergedBusy) {
                if (!b.end().isAfter(cursor)) {
                    continue;
                }
                if (!b.start().isBefore(window.end())) {
                    break;
                }
                if (b.start().isAfter(cursor)) {
                    addIfLongEnough(free, cursor, b.start(), minDuration);
                }
                if (b.end().isAfter(cursor)) {
                    cursor = b.end();
                }
            }
            if (cursor.isBefore(window.end())) {
                addIfLongEnough(free, cursor, window.end(), minDuration);
            }
        }
        return free;
    }

    private static void addIfLongEnough(List<TimeInterval> target, Instant start, Instant end, Duration min) {
        if (!Duration.between(start, end).minus(min).isNegative()) {
            target.add(new TimeInterval(start, end));
        }
    }

    private static Instant at(LocalDate date, int hour, ZoneId zone) {
        if (hour == 24) {
            return date.plusDays(1).atStartOfDay(zone).toInstant();
        }
        return date.atTime(hour, 0).atZone(zone).toInstant();
    }

    private static Instant max(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }

    private static Instant min(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }
}
