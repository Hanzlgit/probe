CREATE TABLE probe_results (
    execution_id VARCHAR(36) NOT NULL,
    target_id VARCHAR(36) NOT NULL,
    target_name VARCHAR(255) NOT NULL,
    target_url VARCHAR(2048) NOT NULL,
    scheduled_at TIMESTAMP NOT NULL,
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP NULL,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    http_status_code INT NULL,
    target_status VARCHAR(20) NOT NULL,
    error_type VARCHAR(50) NULL,
    trace_id VARCHAR(64) NULL,
    worker_instance VARCHAR(255) NULL,
    timeout_millis INT NOT NULL DEFAULT 2000,
    expected_status_min INT NOT NULL DEFAULT 200,
    expected_status_max INT NOT NULL DEFAULT 299,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (execution_id)
);

CREATE INDEX idx_results_target_id ON probe_results(target_id);
CREATE INDEX idx_results_created_at ON probe_results(created_at);
