package com.sre.probe.monitor.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * HTTP client for probe-worker's internal results API.
 * monitor-api does NOT access probe-worker's database directly.
 */
@Service
public class ProbeResultClient {

    private final RestTemplate restTemplate;
    private final String workerBaseUrl;

    public ProbeResultClient(@Value("${probe-worker.base-url}") String workerBaseUrl) {
        this.restTemplate = new RestTemplate();
        this.workerBaseUrl = workerBaseUrl;
    }

    /**
     * Query results from probe-worker, optionally filtered by target.
     * Returns the raw page data for passthrough to the public API.
     */
    public Map<String, Object> listResults(String targetId, Pageable pageable) {
        StringBuilder url = new StringBuilder(workerBaseUrl + "/internal/results?page=")
                .append(pageable.getPageNumber())
                .append("&size=").append(pageable.getPageSize());

        if (targetId != null && !targetId.isBlank()) {
            url.append("&targetId=").append(targetId);
        }

        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                url.toString(),
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {});

        return response.getBody();
    }
}
