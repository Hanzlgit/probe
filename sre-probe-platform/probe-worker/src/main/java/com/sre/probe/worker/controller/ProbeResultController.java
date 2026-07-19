package com.sre.probe.worker.controller;

import com.sre.probe.worker.entity.ProbeResult;
import com.sre.probe.worker.repository.ProbeResultRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/internal/results")
public class ProbeResultController {

    private final ProbeResultRepository repository;

    public ProbeResultController(ProbeResultRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public ResponseEntity<Page<ResultResponse>> listResults(
            @RequestParam(value = "targetId", required = false) String targetId,
            Pageable pageable) {

        Page<ProbeResult> page;
        if (targetId != null && !targetId.isBlank()) {
            page = repository.findByTargetIdOrderByCreatedAtDesc(targetId, pageable);
        } else {
            page = repository.findAll(pageable);
        }

        Page<ResultResponse> response = page.map(ResultResponse::from);
        return ResponseEntity.ok(response);
    }

    /**
     * Internal DTO for result responses — avoids leaking JPA entity structure.
     */
    public record ResultResponse(
            String executionId,
            String targetId,
            String targetName,
            String targetUrl,
            String scheduledAt,
            String startTime,
            String endTime,
            long durationMs,
            Integer httpStatusCode,
            String targetStatus,
            String errorType,
            String traceId,
            String workerInstance,
            String createdAt
    ) {
        static ResultResponse from(ProbeResult r) {
            return new ResultResponse(
                    r.getExecutionId(),
                    r.getTargetId(),
                    r.getTargetName(),
                    r.getTargetUrl(),
                    r.getScheduledAt() != null ? r.getScheduledAt().toString() : null,
                    r.getStartTime() != null ? r.getStartTime().toString() : null,
                    r.getEndTime() != null ? r.getEndTime().toString() : null,
                    r.getDurationMs(),
                    r.getHttpStatusCode(),
                    r.getTargetStatus(),
                    r.getErrorType(),
                    r.getTraceId(),
                    r.getWorkerInstance(),
                    r.getCreatedAt() != null ? r.getCreatedAt().toString() : null
            );
        }
    }
}
