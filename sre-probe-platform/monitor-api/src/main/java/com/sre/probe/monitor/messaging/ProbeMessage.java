package com.sre.probe.monitor.messaging;

import java.time.Instant;

/**
 * Message contract for probe execution requests.
 * Published by monitor-api, consumed by probe-worker.
 */
public record ProbeMessage(
        String executionId,
        String targetId,
        String name,
        String url,
        int timeoutMillis,
        int expectedStatusMin,
        int expectedStatusMax,
        Instant scheduledAt
) {}
