CREATE TABLE probe_targets (
    target_id VARCHAR(36) NOT NULL,
    name VARCHAR(255) NOT NULL,
    url VARCHAR(2048) NOT NULL,
    interval_seconds INT NOT NULL,
    timeout_millis INT NOT NULL,
    expected_status_min INT NOT NULL DEFAULT 200,
    expected_status_max INT NOT NULL DEFAULT 299,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    next_run_at TIMESTAMP NULL,
    version INT NOT NULL DEFAULT 1,
    PRIMARY KEY (target_id)
);
