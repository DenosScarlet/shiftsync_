package com.denos.shiftsync.service;

import com.denos.shiftsync.dto.EntryTypeResponse;
import com.denos.shiftsync.dto.FreeSlotResponse;
import com.denos.shiftsync.dto.OccurrenceResponse;
import com.denos.shiftsync.dto.RecurrenceRequest;
import com.denos.shiftsync.dto.ScheduleEntryRequest;
import com.denos.shiftsync.dto.ScheduleEntryResponse;
import com.denos.shiftsync.entity.RecurrenceFrequency;
import com.denos.shiftsync.entity.RecurringRule;
import com.denos.shiftsync.entity.ScheduleEntry;
import com.denos.shiftsync.exception.ApiException;
import com.denos.shiftsync.repository.EntryTypeRepository;
import com.denos.shiftsync.repository.FriendGroupRepository;
import com.denos.shiftsync.repository.GroupMemberRepository;
import com.denos.shiftsync.repository.RecurringRuleRepository;
import com.denos.shiftsync.repository.ScheduleEntryRepository;
import com.denos.shiftsync.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ScheduleService {

    /** Максимальная длина запрашиваемого периода: ограничивает объём вычислений. */
    private static final Duration MAX_RANGE = Duration.ofDays(92);

    private final ScheduleEntryRepository entryRepository;
    private final RecurringRuleRepository ruleRepository;
    private final EntryTypeRepository entryTypeRepository;
    private final GroupMemberRepository memberRepository;
    private final FriendGroupRepository groupRepository;
    private final UserRepository userRepository;

    /** Конкретное вхождение записи: запись + промежуток времени. */
    private record Occurrence(ScheduleEntry entry, TimeInterval interval) {
    }

    // ---------------------------------------------------------------- справочник

    @Transactional(readOnly = true)
    public List<EntryTypeResponse> entryTypes() {
        return entryTypeRepository.findAll().stream()
                .map(t -> new EntryTypeResponse(t.getId(), t.getCode(), t.getName(), t.getColor()))
                .toList();
    }

    // ---------------------------------------------------------------- CRUD записей

    @Transactional
    public ScheduleEntryResponse create(Long userId, ScheduleEntryRequest request) {
        validateTimes(request);
        ScheduleEntry entry = new ScheduleEntry();
        entry.setUser(userRepository.getReferenceById(userId));
        applyBasics(entry, userId, request);

        if (request.recurrence() != null) {
            RecurringRule rule = new RecurringRule();
            rule.setUser(entry.getUser());
            applyRule(rule, userId, request);
            entry.setRecurringRule(ruleRepository.save(rule));
        }
        entryRepository.saveAndFlush(entry);
        return ScheduleEntryResponse.from(entry);
    }

    @Transactional(readOnly = true)
    public ScheduleEntryResponse getOne(Long userId, Long entryId) {
        return ScheduleEntryResponse.from(findOwn(userId, entryId));
    }

    /**
     * Изменение записи. Клиент присылает version — версию, которую он видел.
     * Если запись с тех пор изменили, версии не совпадут и вернётся 409 (оптимистичная блокировка).
     * Если конфликт случился между чтением и записью внутри самой транзакции,
     * его перехватит Hibernate (UPDATE ... WHERE version = ?) — это тоже даст 409.
     */
    @Transactional
    public ScheduleEntryResponse update(Long userId, Long entryId, ScheduleEntryRequest request) {
        if (request.version() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Укажите version — текущую версию записи");
        }
        validateTimes(request);

        ScheduleEntry entry = findOwn(userId, entryId);
        if (!request.version().equals(entry.getVersion())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Запись уже изменена другим запросом. Обновите данные и повторите");
        }

        applyBasics(entry, userId, request);

        RecurringRule oldRule = entry.getRecurringRule();
        if (request.recurrence() == null) {
            entry.setRecurringRule(null);
            if (oldRule != null) {
                ruleRepository.delete(oldRule);
            }
        } else if (oldRule == null) {
            RecurringRule rule = new RecurringRule();
            rule.setUser(entry.getUser());
            applyRule(rule, userId, request);
            entry.setRecurringRule(ruleRepository.save(rule));
        } else {
            applyRule(oldRule, userId, request);
        }

        // Меняем updatedAt, чтобы запись точно считалась изменённой (и версия выросла),
        // даже если изменилось только правило повторения.
        entry.setUpdatedAt(Instant.now());
        entryRepository.saveAndFlush(entry); // после flush в entry уже новый номер версии
        return ScheduleEntryResponse.from(entry);
    }

    @Transactional
    public void delete(Long userId, Long entryId) {
        ScheduleEntry entry = findOwn(userId, entryId);
        RecurringRule rule = entry.getRecurringRule();
        entryRepository.delete(entry);
        if (rule != null) {
            ruleRepository.delete(rule);
        }
    }

    // ---------------------------------------------------------------- просмотр

    @Transactional(readOnly = true)
    public List<OccurrenceResponse> listMine(Long userId, Instant from, Instant to) {
        validateRange(from, to);
        return toResponses(expand(entryRepository.findCandidatesForOwner(userId, from, to), from, to));
    }

    @Transactional(readOnly = true)
    public List<OccurrenceResponse> groupSchedule(Long userId, Long groupId, Instant from, Instant to) {
        validateRange(from, to);
        requireMember(groupId, userId);
        return toResponses(loadGroupOccurrences(groupId, from, to));
    }

    /**
     * Общее свободное время группы: промежутки внутри дневных окон [dayStartHour, dayEndHour)
     * (по часовому поясу того, кто спрашивает), в которые никто из участников не занят.
     *
     * REPEATABLE READ + readOnly: несколько запросов к расписаниям участников видят один и тот же
     * снимок данных, поэтому результат согласован, а блокировок и ошибок сериализации нет.
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<FreeSlotResponse> freeSlots(Long userId, Long groupId, Instant from, Instant to,
                                            int minMinutes, int dayStartHour, int dayEndHour) {
        validateRange(from, to);
        if (minMinutes < 5 || minMinutes > 24 * 60) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "minMinutes должен быть от 5 до 1440");
        }
        if (dayStartHour < 0 || dayEndHour > 24 || dayStartHour >= dayEndHour) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Часы заданы неверно: нужно 0 <= dayStartHour < dayEndHour <= 24");
        }
        requireMember(groupId, userId);

        List<TimeInterval> busy = loadGroupOccurrences(groupId, from, to).stream()
                .filter(o -> o.entry().isBusy())
                .map(Occurrence::interval)
                .toList();

        List<TimeInterval> windows =
                FreeTimeCalculator.dailyWindows(from, to, userZone(userId), dayStartHour, dayEndHour);

        return FreeTimeCalculator.findFree(busy, windows, Duration.ofMinutes(minMinutes)).stream()
                .map(i -> new FreeSlotResponse(i.start(), i.end(), i.duration().toMinutes()))
                .toList();
    }

    // ---------------------------------------------------------------- вспомогательное

    private ScheduleEntry findOwn(Long userId, Long entryId) {
        // Чужая запись для пользователя «не существует» — не раскрываем сам факт её наличия
        return entryRepository.findByIdAndUserId(entryId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Запись не найдена"));
    }

    private void requireMember(Long groupId, Long userId) {
        if (!memberRepository.existsByGroupIdAndUserId(groupId, userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Вы не участник этой группы");
        }
    }

    private void validateTimes(ScheduleEntryRequest request) {
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Окончание должно быть позже начала");
        }
    }

    private void validateRange(Instant from, Instant to) {
        if (!to.isAfter(from)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Параметр to должен быть позже from");
        }
        if (Duration.between(from, to).compareTo(MAX_RANGE) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Период не должен превышать 92 дня");
        }
    }

    private void applyBasics(ScheduleEntry entry, Long userId, ScheduleEntryRequest r) {
        entry.setTitle(r.title() == null || r.title().isBlank() ? null : r.title().trim());
        entry.setStartsAt(r.startsAt());
        entry.setEndsAt(r.endsAt());
        entry.setBusy(r.busy() == null || r.busy());

        if (r.groupId() == null) {
            entry.setGroup(null);
        } else {
            requireMemberForEntry(r.groupId(), userId);
            entry.setGroup(groupRepository.getReferenceById(r.groupId()));
        }

        if (r.entryTypeId() == null) {
            entry.setEntryType(null);
        } else {
            entry.setEntryType(entryTypeRepository.findById(r.entryTypeId())
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Неизвестный тип записи")));
        }
    }

    private void requireMemberForEntry(Long groupId, Long userId) {
        if (!memberRepository.existsByGroupIdAndUserId(groupId, userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Вы не участник указанной группы");
        }
    }

    private void applyRule(RecurringRule rule, Long userId, ScheduleEntryRequest request) {
        RecurrenceRequest r = request.recurrence();
        if (r.frequency() != RecurrenceFrequency.WEEKLY && r.byDay() != null && !r.byDay().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "byDay можно указывать только для WEEKLY");
        }
        if (r.untilDate() != null) {
            var firstDate = request.startsAt().atZone(userZone(userId)).toLocalDate();
            if (r.untilDate().isBefore(firstDate)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "untilDate раньше даты начала записи");
            }
        }
        rule.setFrequency(r.frequency());
        rule.setIntervalCount(r.interval() == null ? 1 : r.interval());
        rule.setByDay(RecurrenceExpander.formatByDay(r.byDay()));
        rule.setUntilDate(r.untilDate());
        rule.setOccurrences(r.occurrences());
    }

    private List<Occurrence> loadGroupOccurrences(Long groupId, Instant from, Instant to) {
        List<Long> memberIds = memberRepository.findAllByGroupIdWithUser(groupId).stream()
                .map(m -> m.getUser().getId())
                .toList();
        return expand(entryRepository.findCandidatesForGroup(memberIds, groupId, from, to), from, to);
    }

    /** Превращает записи (в том числе повторяющиеся) в конкретные вхождения внутри периода. */
    private List<Occurrence> expand(List<ScheduleEntry> entries, Instant from, Instant to) {
        List<Occurrence> result = new ArrayList<>();
        for (ScheduleEntry e : entries) {
            RecurringRule rule = e.getRecurringRule();
            List<TimeInterval> intervals = rule == null
                    ? RecurrenceExpander.single(e.getStartsAt(), e.getEndsAt(), from, to)
                    : RecurrenceExpander.expand(
                            e.getStartsAt(), e.getEndsAt(), zoneOf(e.getUser().getTimezone()),
                            rule.getFrequency(), rule.getIntervalCount(),
                            RecurrenceExpander.parseByDay(rule.getByDay()),
                            rule.getUntilDate(), rule.getOccurrences(), from, to);
            for (TimeInterval interval : intervals) {
                result.add(new Occurrence(e, interval));
            }
        }
        result.sort(Comparator.comparing((Occurrence o) -> o.interval().start()));
        return result;
    }

    private List<OccurrenceResponse> toResponses(List<Occurrence> occurrences) {
        return occurrences.stream()
                .map(o -> new OccurrenceResponse(
                        o.entry().getId(),
                        o.entry().getUser().getId(),
                        o.entry().getUser().getDisplayName(),
                        o.entry().getTitle(),
                        o.interval().start(),
                        o.interval().end(),
                        o.entry().isBusy(),
                        o.entry().getRecurringRule() != null,
                        o.entry().getVersion()))
                .toList();
    }

    private ZoneId userZone(Long userId) {
        return userRepository.findById(userId)
                .map(u -> zoneOf(u.getTimezone()))
                .orElse(ZoneOffset.UTC);
    }

    private static ZoneId zoneOf(String id) {
        try {
            return ZoneId.of(id);
        } catch (DateTimeException | NullPointerException e) {
            return ZoneOffset.UTC;
        }
    }
}
