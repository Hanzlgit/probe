package com.sre.probe.monitor.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateTargetRequest(
        @NotBlank String name,
        @NotBlank String url,
        @NotNull @Positive @Max(3600) int intervalSeconds,
        @NotNull @Positive @Max(30000) int timeoutMillis,
        @Min(100) @Max(599) int expectedStatusMin,
        @Min(100) @Max(599) int expectedStatusMax
) {}
