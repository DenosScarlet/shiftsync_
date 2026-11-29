package com.denos.shiftsync.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/** Правило повторения: хранится одной строкой, отдельные вхождения вычисляются при запросе. */
@Entity
@Table(name = "recurring_rules")
@Getter
@Setter
@NoArgsConstructor
public class RecurringRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequency", nullable = false, length = 10)
    private RecurrenceFrequency frequency;

    @Column(name = "interval_count", nullable = false)
    private Integer intervalCount = 1;

    /** Дни недели для WEEKLY в виде 'MON,WED,FRI' (пусто — день недели первого вхождения). */
    @Column(name = "by_day", length = 30)
    private String byDay;

    /** Последняя дата повторения включительно (в часовом поясе пользователя). */
    @Column(name = "until_date")
    private LocalDate untilDate;

    /** Общее число вхождений, включая первое. */
    @Column(name = "occurrences")
    private Integer occurrences;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }
}
