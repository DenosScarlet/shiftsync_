package com.denos.shiftsync.service;

import java.time.Duration;
import java.time.Instant;

/** Промежуток времени [start, end). */
public record TimeInterval(Instant start, Instant end) {

    public TimeInterval {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Конец промежутка должен быть позже начала");
        }
    }

    public Duration duration() {
        return Duration.between(start, end);
    }
}
