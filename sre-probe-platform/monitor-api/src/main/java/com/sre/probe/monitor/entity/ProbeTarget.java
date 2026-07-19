package com.sre.probe.monitor.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "probe_targets")
public class ProbeTarget {

    @Id
    @Column(name = "target_id", length = 36, nullable = false)
    private String targetId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, length = 2048)
    private String url;

    @Column(name = "interval_seconds", nullable = false)
    private int intervalSeconds;

    @Column(name = "timeout_millis", nullable = false)
    private int timeoutMillis;

    @Column(name = "expected_status_min", nullable = false)
    private int expectedStatusMin = 200;

    @Column(name = "expected_status_max", nullable = false)
    private int expectedStatusMax = 299;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "next_run_at")
    private Instant nextRunAt;

    @Version
    @Column(nullable = false)
    private int version = 1;

    @PrePersist
    void onCreate() {
        if (targetId == null || targetId.isBlank()) {
            targetId = UUID.randomUUID().toString();
        }
        createdAt = Instant.now();
        updatedAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public ProbeTarget() {
    }

    // Getters and setters

    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public int getIntervalSeconds() {
        return intervalSeconds;
    }

    public void setIntervalSeconds(int intervalSeconds) {
        this.intervalSeconds = intervalSeconds;
    }

    public int getTimeoutMillis() {
        return timeoutMillis;
    }

    public void setTimeoutMillis(int timeoutMillis) {
        this.timeoutMillis = timeoutMillis;
    }

    public int getExpectedStatusMin() {
        return expectedStatusMin;
    }

    public void setExpectedStatusMin(int expectedStatusMin) {
        this.expectedStatusMin = expectedStatusMin;
    }

    public int getExpectedStatusMax() {
        return expectedStatusMax;
    }

    public void setExpectedStatusMax(int expectedStatusMax) {
        this.expectedStatusMax = expectedStatusMax;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getNextRunAt() {
        return nextRunAt;
    }

    public void setNextRunAt(Instant nextRunAt) {
        this.nextRunAt = nextRunAt;
    }

    public int getVersion() {
        return version;
    }
}
