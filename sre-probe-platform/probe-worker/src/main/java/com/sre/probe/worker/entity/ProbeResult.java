package com.sre.probe.worker.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "probe_results")
public class ProbeResult {

    @Id
    @Column(name = "execution_id", length = 36, nullable = false)
    private String executionId;

    @Column(name = "target_id", length = 36, nullable = false)
    private String targetId;

    @Column(name = "target_name", nullable = false, length = 255)
    private String targetName;

    @Column(name = "target_url", nullable = false, length = 2048)
    private String targetUrl;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "end_time")
    private Instant endTime;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "http_status_code")
    private Integer httpStatusCode;

    @Column(name = "target_status", nullable = false, length = 20)
    private String targetStatus;

    @Column(name = "error_type", length = 50)
    private String errorType;

    @Column(name = "trace_id", length = 64)
    private String traceId;

    @Column(name = "worker_instance", length = 255)
    private String workerInstance;

    @Column(name = "timeout_millis", nullable = false)
    private int timeoutMillis = 2000;

    @Column(name = "expected_status_min", nullable = false)
    private int expectedStatusMin = 200;

    @Column(name = "expected_status_max", nullable = false)
    private int expectedStatusMax = 299;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public ProbeResult() {
    }

    // Getters and setters

    public String getExecutionId() { return executionId; }
    public void setExecutionId(String executionId) { this.executionId = executionId; }

    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }

    public String getTargetName() { return targetName; }
    public void setTargetName(String targetName) { this.targetName = targetName; }

    public String getTargetUrl() { return targetUrl; }
    public void setTargetUrl(String targetUrl) { this.targetUrl = targetUrl; }

    public Instant getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(Instant scheduledAt) { this.scheduledAt = scheduledAt; }

    public Instant getStartTime() { return startTime; }
    public void setStartTime(Instant startTime) { this.startTime = startTime; }

    public Instant getEndTime() { return endTime; }
    public void setEndTime(Instant endTime) { this.endTime = endTime; }

    public long getDurationMs() { return durationMs; }
    public void setDurationMs(long durationMs) { this.durationMs = durationMs; }

    public Integer getHttpStatusCode() { return httpStatusCode; }
    public void setHttpStatusCode(Integer httpStatusCode) { this.httpStatusCode = httpStatusCode; }

    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }

    public String getErrorType() { return errorType; }
    public void setErrorType(String errorType) { this.errorType = errorType; }

    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }

    public String getWorkerInstance() { return workerInstance; }
    public void setWorkerInstance(String workerInstance) { this.workerInstance = workerInstance; }

    public int getTimeoutMillis() { return timeoutMillis; }
    public void setTimeoutMillis(int timeoutMillis) { this.timeoutMillis = timeoutMillis; }

    public int getExpectedStatusMin() { return expectedStatusMin; }
    public void setExpectedStatusMin(int expectedStatusMin) { this.expectedStatusMin = expectedStatusMin; }

    public int getExpectedStatusMax() { return expectedStatusMax; }
    public void setExpectedStatusMax(int expectedStatusMax) { this.expectedStatusMax = expectedStatusMax; }

    public Instant getCreatedAt() { return createdAt; }
}
