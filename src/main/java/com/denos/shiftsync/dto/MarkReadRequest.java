package com.denos.shiftsync.dto;

import jakarta.validation.constraints.NotNull;

public record MarkReadRequest(@NotNull Long lastMessageId) {
}
