package com.sre.probe.monitor.controller;

import com.sre.probe.monitor.dto.CreateTargetRequest;
import com.sre.probe.monitor.dto.ProbeTargetResponse;
import com.sre.probe.monitor.dto.RunProbeResponse;
import com.sre.probe.monitor.dto.ToggleEnabledRequest;
import com.sre.probe.monitor.service.ProbeTargetService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/probe-targets")
public class ProbeTargetController {

    private final ProbeTargetService service;

    public ProbeTargetController(ProbeTargetService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ProbeTargetResponse> create(@Valid @RequestBody CreateTargetRequest request) {
        ProbeTargetResponse response = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<Page<ProbeTargetResponse>> list(Pageable pageable) {
        Page<ProbeTargetResponse> page = service.list(pageable);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/{targetId}")
    public ResponseEntity<ProbeTargetResponse> get(@PathVariable String targetId) {
        ProbeTargetResponse response = service.get(targetId);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{targetId}")
    public ResponseEntity<ProbeTargetResponse> update(
            @PathVariable String targetId,
            @Valid @RequestBody CreateTargetRequest request) {
        ProbeTargetResponse response = service.update(targetId, request);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{targetId}/enable")
    public ResponseEntity<ProbeTargetResponse> toggleEnabled(
            @PathVariable String targetId,
            @Valid @RequestBody ToggleEnabledRequest request) {
        ProbeTargetResponse response = service.toggleEnabled(targetId, request);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{targetId}")
    public ResponseEntity<Void> delete(@PathVariable String targetId) {
        service.delete(targetId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{targetId}/run")
    public ResponseEntity<RunProbeResponse> run(@PathVariable String targetId) {
        RunProbeResponse response = service.run(targetId);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }
}
