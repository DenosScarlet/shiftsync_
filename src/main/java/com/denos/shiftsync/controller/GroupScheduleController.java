package com.denos.shiftsync.controller;

import com.denos.shiftsync.dto.FreeSlotResponse;
import com.denos.shiftsync.dto.OccurrenceResponse;
import com.denos.shiftsync.security.CurrentUser;
import com.denos.shiftsync.service.ScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/groups/{groupId}")
@RequiredArgsConstructor
public class GroupScheduleController {

    private final ScheduleService scheduleService;

    /** Расписание всех участников группы за период. */
    @GetMapping("/schedule")
    public List<OccurrenceResponse> schedule(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId,
                                             @RequestParam Instant from, @RequestParam Instant to) {
        return scheduleService.groupSchedule(CurrentUser.id(jwt), groupId, from, to);
    }

    /**
     * Общее свободное время группы. Дневное окно (по умолчанию 8:00–22:00) считается
     * по часовому поясу пользователя, который делает запрос.
     */
    @GetMapping("/free-slots")
    public List<FreeSlotResponse> freeSlots(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId,
                                            @RequestParam Instant from, @RequestParam Instant to,
                                            @RequestParam(defaultValue = "60") int minMinutes,
                                            @RequestParam(defaultValue = "8") int dayStartHour,
                                            @RequestParam(defaultValue = "22") int dayEndHour) {
        return scheduleService.freeSlots(
                CurrentUser.id(jwt), groupId, from, to, minMinutes, dayStartHour, dayEndHour);
    }
}
