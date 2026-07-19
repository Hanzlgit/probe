package com.sre.probe.monitor.dto;

public record RunProbeResponse(
        String executionId,
        String targetId,
        String status
) {}
