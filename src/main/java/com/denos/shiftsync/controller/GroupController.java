package com.denos.shiftsync.controller;

import com.denos.shiftsync.dto.CreateGroupRequest;
import com.denos.shiftsync.dto.GroupDetailsResponse;
import com.denos.shiftsync.dto.GroupResponse;
import com.denos.shiftsync.dto.InvitationResponse;
import com.denos.shiftsync.security.CurrentUser;
import com.denos.shiftsync.service.GroupService;
import com.denos.shiftsync.service.InvitationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/groups")
@RequiredArgsConstructor
public class GroupController {

    private final GroupService groupService;
    private final InvitationService invitationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateGroupRequest request) {
        return groupService.create(CurrentUser.id(jwt), request.name());
    }

    @GetMapping
    public List<GroupResponse> myGroups(@AuthenticationPrincipal Jwt jwt) {
        return groupService.listForUser(CurrentUser.id(jwt));
    }

    @GetMapping("/{groupId}")
    public GroupDetailsResponse details(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId) {
        return groupService.getDetails(groupId, CurrentUser.id(jwt));
    }

    @PostMapping("/{groupId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationResponse createInvitation(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId) {
        return invitationService.create(groupId, CurrentUser.id(jwt));
    }
}
