package com.sre.probe.simulator.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Provides controlled HTTP endpoints that simulate various target behaviors.
 * This service does NOT integrate with platform telemetry — it is a black-box dependency.
 */
@RestController
public class SimulatorController {

    /**
     * Stable normal endpoint — always returns 200 OK.
     */
    @GetMapping("/")
    public ResponseEntity<Map<String, Object>> normal() {
        return ResponseEntity.ok(Map.of(
                "status", "ok",
                "message", "Target is healthy"
        ));
    }
}
