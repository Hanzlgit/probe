package com.sre.probe.monitor.dto;

import com.sre.probe.monitor.entity.ProbeTarget;

import java.time.Instant;

public record ProbeTargetResponse(
        String targetId,
        String name,
        String url,
        int intervalSeconds,
        int timeoutMillis,
        int expectedStatusMin,
        int expectedStatusMax,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt,
        Instant nextRunAt,
        int version
) {
    public static ProbeTargetResponse from(ProbeTarget entity) {
        return new ProbeTargetResponse(
                entity.getTargetId(),
                entity.getName(),
                entity.getUrl(),
                entity.getIntervalSeconds(),
                entity.getTimeoutMillis(),
                entity.getExpectedStatusMin(),
                entity.getExpectedStatusMax(),
                entity.isEnabled(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getNextRunAt(),
                entity.getVersion()
        );
    }
}
