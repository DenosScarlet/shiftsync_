package com.denos.shiftsync.controller;

import com.denos.shiftsync.dto.GroupResponse;
import com.denos.shiftsync.security.CurrentUser;
import com.denos.shiftsync.service.InvitationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invitations")
@RequiredArgsConstructor
public class InvitationController {

    private final InvitationService invitationService;

    /** Вступить в группу по коду приглашения. */
    @PostMapping("/{code}/accept")
    public GroupResponse accept(@AuthenticationPrincipal Jwt jwt, @PathVariable String code) {
        return invitationService.accept(code, CurrentUser.id(jwt));
    }
}
