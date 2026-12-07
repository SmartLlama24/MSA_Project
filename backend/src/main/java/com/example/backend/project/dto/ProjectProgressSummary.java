package com.example.backend.project.dto;

import java.time.Instant;
import java.util.UUID;

public record ProjectProgressSummary(
        UUID projectId,
        long totalStepCount,
        long completedStepCount,
        Instant lastStepCompletedAt) {
}
