package com.sre.probe.monitor.controller;

import com.sre.probe.monitor.service.ProbeResultClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProbeResultControllerTest {

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();
    private static final String TEST_USERNAME = "admin";
    private static final String TEST_PASSWORD = "admin123";
    private static final String PASSWORD_HASH = ENCODER.encode(TEST_PASSWORD);
    private static final String TEST_SECRET = "test-secret-key-for-jwt-signing-256-bit!!";

    @MockBean
    private ProbeResultClient probeResultClient;

    @LocalServerPort
    private int port;

    private RestTemplate restTemplate;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("auth.admin.username", () -> TEST_USERNAME);
        registry.add("auth.admin.password-hash", () -> PASSWORD_HASH);
        registry.add("auth.jwt.secret", () -> TEST_SECRET);
        registry.add("auth.jwt.expiration-minutes", () -> "30");
        registry.add("spring.datasource.url",
                () -> "jdbc:h2:mem:monitor_api;MODE=MySQL;DATABASE_TO_LOWER=TRUE");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect",
                () -> "org.hibernate.dialect.H2Dialect");
        registry.add("management.health.rabbit.enabled", () -> "false");
    }

    @BeforeEach
    void setUp() {
        restTemplate = new RestTemplate(new BufferingClientHttpRequestFactory(
                new JdkClientHttpRequestFactory()));
        restTemplate.setErrorHandler(new DefaultResponseErrorHandler() {
            @Override
            public boolean hasError(org.springframework.http.client.ClientHttpResponse response) {
                return false;
            }
        });
    }

    private String obtainToken() {
        Map<String, String> body = Map.of("username", TEST_USERNAME, "password", TEST_PASSWORD);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);
        ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl() + "/api/auth/login", request, Map.class);
        return response.getBody().get("token").toString();
    }

    private HttpEntity<Void> authHeader(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(headers);
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    // ── S3: Query results — happy path ────────────────────────────────────

    @Test
    void queryResultsReturnsPaginatedData() {
        String token = obtainToken();

        // Mock the internal probe-worker response
        Map<String, Object> mockResult = new LinkedHashMap<>();
        mockResult.put("executionId", "exec-001");
        mockResult.put("targetId", "target-001");
        mockResult.put("targetName", "Test Target");
        mockResult.put("targetUrl", "https://example.com/health");
        mockResult.put("scheduledAt", "2024-01-01T00:00:00Z");
        mockResult.put("startTime", "2024-01-01T00:00:01Z");
        mockResult.put("endTime", "2024-01-01T00:00:02Z");
        mockResult.put("durationMs", 1000);
        mockResult.put("httpStatusCode", 200);
        mockResult.put("targetStatus", "UP");
        mockResult.put("errorType", null);
        mockResult.put("traceId", null);
        mockResult.put("workerInstance", null);
        mockResult.put("createdAt", "2024-01-01T00:00:02Z");

        Map<String, Object> mockPage = Map.of(
                "content", List.of(mockResult),
                "totalElements", 1,
                "totalPages", 1,
                "number", 0,
                "size", 20
        );

        when(probeResultClient.listResults(eq("target-001"), any()))
                .thenReturn(mockPage);

        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-results?targetId=target-001",
                HttpMethod.GET,
                authHeader(token),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();

        Object content = response.getBody().get("content");
        assertThat(content).isInstanceOf(List.class);
        List<?> contentList = (List<?>) content;
        assertThat(contentList).hasSize(1);

        Map<String, Object> firstResult = (Map<String, Object>) contentList.get(0);
        assertThat(firstResult.get("executionId")).isEqualTo("exec-001");
        assertThat(firstResult.get("targetStatus")).isEqualTo("UP");
        assertThat(firstResult.get("httpStatusCode")).isEqualTo(200);
        assertThat(firstResult.get("durationMs")).isEqualTo(1000);
    }

    // ── S3b: Query results — empty ────────────────────────────────────────

    @Test
    void queryResultsWithNoDataReturnsEmptyPage() {
        String token = obtainToken();

        Map<String, Object> emptyPage = Map.of(
                "content", List.of(),
                "totalElements", 0,
                "totalPages", 0,
                "number", 0,
                "size", 20
        );

        when(probeResultClient.listResults(eq("unknown-target"), any()))
                .thenReturn(emptyPage);

        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-results?targetId=unknown-target",
                HttpMethod.GET,
                authHeader(token),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();

        Object content = response.getBody().get("content");
        assertThat(content).isInstanceOf(List.class);
        assertThat((List<?>) content).isEmpty();
    }

    // ── S4: Query results — without JWT ───────────────────────────────────

    @Test
    void queryResultsWithoutTokenReturns401() {
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-results",
                HttpMethod.GET,
                HttpEntity.EMPTY,
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
