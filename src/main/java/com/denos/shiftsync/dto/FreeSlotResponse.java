package com.denos.shiftsync.dto;

import java.time.Instant;

public record FreeSlotResponse(Instant startsAt, Instant endsAt, long minutes) {
}
