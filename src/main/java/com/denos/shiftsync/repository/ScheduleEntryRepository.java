package com.denos.shiftsync.repository;

import com.denos.shiftsync.entity.ScheduleEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ScheduleEntryRepository extends JpaRepository<ScheduleEntry, Long> {

    /** Запись можно найти только по паре (id, владелец): чужие записи для пользователя «не существуют». */
    Optional<ScheduleEntry> findByIdAndUserId(Long id, Long userId);

    /**
     * Записи пользователя, которые могут попасть в период [from, to):
     * обычные — если пересекаются с периодом; повторяющиеся — если начались до его конца
     * (сами вхождения вычисляются позже в памяти).
     */
    @Query("""
            select e from ScheduleEntry e
            join fetch e.user
            left join fetch e.recurringRule
            where e.user.id = :userId
              and e.startsAt < :to
              and (e.recurringRule is not null or e.endsAt > :from)
            """)
    List<ScheduleEntry> findCandidatesForOwner(@Param("userId") Long userId,
                                               @Param("from") Instant from,
                                               @Param("to") Instant to);

    /**
     * То же для участников группы. Запись видна в группе, если она не привязана
     * ни к какой группе или привязана именно к этой.
     */
    @Query("""
            select e from ScheduleEntry e
            join fetch e.user
            left join fetch e.recurringRule
            where e.user.id in :userIds
              and (e.group is null or e.group.id = :groupId)
              and e.startsAt < :to
              and (e.recurringRule is not null or e.endsAt > :from)
            """)
    List<ScheduleEntry> findCandidatesForGroup(@Param("userIds") Collection<Long> userIds,
                                               @Param("groupId") Long groupId,
                                               @Param("from") Instant from,
                                               @Param("to") Instant to);
}
