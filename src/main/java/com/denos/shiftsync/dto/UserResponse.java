package com.denos.shiftsync.dto;

public record UserResponse(
        Long id,
        String email,
        String displayName,
        String timezone
) {
}
