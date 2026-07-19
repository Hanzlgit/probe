package com.sre.probe.monitor.dto;

import jakarta.validation.constraints.NotNull;

public record ToggleEnabledRequest(
        @NotNull Boolean enabled
) {}
