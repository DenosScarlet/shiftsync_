package com.denos.shiftsync.dto;

import java.time.Instant;

public record InvitationResponse(String code, Instant expiresAt) {
}
