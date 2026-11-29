package com.denos.shiftsync.controller;

import com.denos.shiftsync.dto.EntryTypeResponse;
import com.denos.shiftsync.dto.OccurrenceResponse;
import com.denos.shiftsync.dto.ScheduleEntryRequest;
import com.denos.shiftsync.dto.ScheduleEntryResponse;
import com.denos.shiftsync.security.CurrentUser;
import com.denos.shiftsync.service.ScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/schedule")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    @GetMapping("/entry-types")
    public List<EntryTypeResponse> entryTypes() {
        return scheduleService.entryTypes();
    }

    /** Моё расписание за период: конкретные вхождения (повторяющиеся записи раскрыты). */
    @GetMapping("/entries")
    public List<OccurrenceResponse> mine(@AuthenticationPrincipal Jwt jwt,
                                         @RequestParam Instant from, @RequestParam Instant to) {
        return scheduleService.listMine(CurrentUser.id(jwt), from, to);
    }

    @GetMapping("/entries/{id}")
    public ScheduleEntryResponse getOne(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return scheduleService.getOne(CurrentUser.id(jwt), id);
    }

    @PostMapping("/entries")
    @ResponseStatus(HttpStatus.CREATED)
    public ScheduleEntryResponse create(@AuthenticationPrincipal Jwt jwt,
                                        @Valid @RequestBody ScheduleEntryRequest request) {
        return scheduleService.create(CurrentUser.id(jwt), request);
    }

    @PutMapping("/entries/{id}")
    public ScheduleEntryResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                        @Valid @RequestBody ScheduleEntryRequest request) {
        return scheduleService.update(CurrentUser.id(jwt), id, request);
    }

    @DeleteMapping("/entries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        scheduleService.delete(CurrentUser.id(jwt), id);
    }
}
