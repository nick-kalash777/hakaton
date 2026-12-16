package ru.hackathon.hiring.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public record HistoryEntry(
        ApplicationStatus fromStatus,
        ApplicationStatus toStatus,
        Role actorRole,
        String reason,
        Instant changedAt) {

    public static HistoryEntry now(ApplicationStatus from, ApplicationStatus to, Role actorRole, String reason) {
        return new HistoryEntry(from, to, actorRole, reason, Instant.now().truncatedTo(ChronoUnit.MILLIS));
    }
}
