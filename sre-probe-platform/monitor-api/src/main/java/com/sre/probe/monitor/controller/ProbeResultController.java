package com.sre.probe.monitor.controller;

import com.sre.probe.monitor.service.ProbeResultClient;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/probe-results")
public class ProbeResultController {

    private final ProbeResultClient client;

    public ProbeResultController(ProbeResultClient client) {
        this.client = client;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listResults(
            @RequestParam(value = "targetId", required = false) String targetId,
            Pageable pageable) {

        Map<String, Object> results = client.listResults(targetId, pageable);
        return ResponseEntity.ok(results);
    }
}
