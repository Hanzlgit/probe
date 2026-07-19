package com.sre.probe.monitor;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.sre.probe.monitor.messaging.ProbeMessage;
import com.sre.probe.monitor.service.ProbeResultClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.RestTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Full end-to-end tracer bullet: login → create target → run now →
 * RabbitMQ → probe worker → HTTP call (WireMock) → MySQL → query results.
 *
 * Requires Docker. Tagged "e2e" so CI can exclude it when Docker is unavailable.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@Tag("e2e")
@Import(ProbeEndToEndTest.E2ETestConfig.class)
class ProbeEndToEndTest {

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();
    private static final String TEST_USERNAME = "admin";
    private static final String TEST_PASSWORD = "admin123";
    private static final String PASSWORD_HASH = ENCODER.encode(TEST_PASSWORD);
    private static final String TEST_SECRET = "test-secret-key-for-jwt-signing-256-bit!!";

    @Container
    static RabbitMQContainer rabbitMQ = new RabbitMQContainer("rabbitmq:3.13-management");

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("probe_worker")
            .withUsername("test")
            .withPassword("test");

    static WireMockServer wireMock;

    @LocalServerPort
    private int port;

    @MockBean
    private ProbeResultClient probeResultClient;

    @Autowired
    private JdbcTemplate workerJdbc;

    private RestTemplate restTemplate;

    /**
     * Test configuration that creates probe-worker-equivalent infrastructure
     * within the monitor-api test context.
     */
    @TestConfiguration
    static class E2ETestConfig {

        @Bean
        DataSource workerDataSource() {
            DriverManagerDataSource ds = new DriverManagerDataSource();
            ds.setUrl(mysql.getJdbcUrl());
            ds.setUsername(mysql.getUsername());
            ds.setPassword(mysql.getPassword());
            ds.setDriverClassName("com.mysql.cj.jdbc.Driver");
            return ds;
        }

        @Bean
        JdbcTemplate workerJdbcTemplate(DataSource workerDataSource) {
            JdbcTemplate jdbc = new JdbcTemplate(workerDataSource);
            jdbc.execute("""
                CREATE TABLE IF NOT EXISTS probe_results (
                    execution_id VARCHAR(36) NOT NULL PRIMARY KEY,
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
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
            """);
            return jdbc;
        }

        /**
         * Minimal probe worker listener: consumes from the probe queue,
         * executes HTTP GET, and persists the result to MySQL.
         */
        @Bean
        Object probeWorkerListener(JdbcTemplate workerJdbcTemplate) {
            return new Object() {
                private final HttpClient httpClient = HttpClient.newBuilder()
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .connectTimeout(Duration.ofSeconds(5))
                        .build();

                @RabbitListener(queues = "#{probeQueue.name}", ackMode = "MANUAL")
                public void onMessage(ProbeMessage message) throws Exception {
                    Instant start = Instant.now();
                    Integer httpStatusCode = null;
                    String targetStatus = "ERROR";
                    String errorType = null;

                    try {
                        HttpRequest request = HttpRequest.newBuilder()
                                .uri(URI.create(message.url()))
                                .timeout(Duration.ofMillis(message.timeoutMillis()))
                                .GET()
                                .build();
                        HttpResponse<String> response = httpClient.send(request,
                                HttpResponse.BodyHandlers.ofString());
                        Instant end = Instant.now();
                        httpStatusCode = response.statusCode();

                        if (httpStatusCode >= message.expectedStatusMin()
                                && httpStatusCode <= message.expectedStatusMax()) {
                            targetStatus = "UP";
                        } else {
                            targetStatus = "DOWN";
                        }

                        long durationMs = Duration.between(start, end).toMillis();

                        workerJdbcTemplate.update(
                                "INSERT INTO probe_results (execution_id, target_id, target_name, target_url, " +
                                "scheduled_at, start_time, end_time, duration_ms, http_status_code, " +
                                "target_status, error_type, timeout_millis, expected_status_min, expected_status_max) " +
                                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                                message.executionId(), message.targetId(), message.name(), message.url(),
                                message.scheduledAt(), start, end, durationMs, httpStatusCode,
                                targetStatus, errorType, message.timeoutMillis(),
                                message.expectedStatusMin(), message.expectedStatusMax());
                    } catch (Exception e) {
                        Instant end = Instant.now();
                        long durationMs = Duration.between(start, end).toMillis();

                        String errType = "UNKNOWN";
                        String msg = e.getMessage() != null ? e.getMessage() : "";
                        if (msg.contains("timed out") || msg.contains("Timeout")) {
                            errType = "TIMEOUT";
                        } else if (msg.contains("Connection refused")) {
                            errType = "CONNECTION_REFUSED";
                        }

                        workerJdbcTemplate.update(
                                "INSERT INTO probe_results (execution_id, target_id, target_name, target_url, " +
                                "scheduled_at, start_time, end_time, duration_ms, http_status_code, " +
                                "target_status, error_type, timeout_millis, expected_status_min, expected_status_max) " +
                                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                                message.executionId(), message.targetId(), message.name(), message.url(),
                                message.scheduledAt(), start, end, durationMs, null,
                                targetStatus, errType, message.timeoutMillis(),
                                message.expectedStatusMin(), message.expectedStatusMax());
                    }
                }
            };
        }
    }

    @BeforeAll
    static void startWireMock() {
        wireMock = new WireMockServer(options().dynamicPort());
        wireMock.start();
        wireMock.stubFor(get(urlEqualTo("/health"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":\"ok\"}")));
    }

    @AfterAll
    static void stopWireMock() {
        wireMock.stop();
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        // Auth
        registry.add("auth.admin.username", () -> TEST_USERNAME);
        registry.add("auth.admin.password-hash", () -> PASSWORD_HASH);
        registry.add("auth.jwt.secret", () -> TEST_SECRET);
        registry.add("auth.jwt.expiration-minutes", () -> "30");

        // monitor-api datasource (H2)
        registry.add("spring.datasource.url",
                () -> "jdbc:h2:mem:monitor_api;MODE=MySQL;DATABASE_TO_LOWER=TRUE");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect",
                () -> "org.hibernate.dialect.H2Dialect");

        // RabbitMQ
        registry.add("spring.rabbitmq.host", rabbitMQ::getHost);
        registry.add("spring.rabbitmq.port", rabbitMQ::getAmqpPort);
        registry.add("spring.rabbitmq.username", rabbitMQ::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbitMQ::getAdminPassword);

        // Target security — allow localhost for WireMock
        registry.add("target.security.allowed-domains[0]", () -> "localhost");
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
        // Clear previous results
        workerJdbc.execute("DELETE FROM probe_results");
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private String obtainToken() {
        Map<String, String> body = Map.of("username", TEST_USERNAME, "password", TEST_PASSWORD);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);
        ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl() + "/api/auth/login", request, Map.class);
        return response.getBody().get("token").toString();
    }

    private HttpEntity<?> authRequest(String token, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    private HttpEntity<Void> authHeader(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(headers);
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    // ── S5: Full end-to-end tracer bullet ─────────────────────────────────

    @Test
    void fullTracerBulletExecutesProbeAndPersistsResult() throws Exception {
        String targetUrl = "http://localhost:" + wireMock.port() + "/health";

        // Step 1: Login
        String token = obtainToken();

        // Step 2: Create a probe target
        Map<String, Object> createBody = Map.of(
                "name", "E2E Test Target",
                "url", targetUrl,
                "intervalSeconds", 30,
                "timeoutMillis", 5000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );
        ResponseEntity<Map> createResp = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, createBody),
                Map.class);
        assertThat(createResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String targetId = createResp.getBody().get("targetId").toString();

        // Step 3: Run the probe immediately
        ResponseEntity<Map> runResp = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/" + targetId + "/run",
                HttpMethod.POST,
                authHeader(token),
                Map.class);
        assertThat(runResp.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        String executionId = runResp.getBody().get("executionId").toString();
        assertThat(executionId).isNotEmpty();

        // Step 4: Mock ProbeResultClient to read from MySQL directly
        when(probeResultClient.listResults(eq(targetId), any(Pageable.class)))
                .thenAnswer(inv -> {
                    List<Map<String, Object>> rows = workerJdbc.queryForList(
                            "SELECT * FROM probe_results WHERE target_id = ? ORDER BY created_at DESC",
                            targetId);
                    List<Map<String, Object>> content = rows.stream().map(row -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("executionId", row.get("execution_id"));
                        m.put("targetId", row.get("target_id"));
                        m.put("targetName", row.get("target_name"));
                        m.put("targetUrl", row.get("target_url"));
                        m.put("scheduledAt", String.valueOf(row.get("scheduled_at")));
                        m.put("startTime", String.valueOf(row.get("start_time")));
                        m.put("endTime", row.get("end_time") != null ? String.valueOf(row.get("end_time")) : null);
                        m.put("durationMs", row.get("duration_ms"));
                        m.put("httpStatusCode", row.get("http_status_code"));
                        m.put("targetStatus", row.get("target_status"));
                        m.put("errorType", row.get("error_type"));
                        m.put("traceId", row.get("trace_id"));
                        m.put("workerInstance", row.get("worker_instance"));
                        m.put("createdAt", String.valueOf(row.get("created_at")));
                        return m;
                    }).toList();

                    Map<String, Object> page = new LinkedHashMap<>();
                    page.put("content", content);
                    page.put("totalElements", content.size());
                    page.put("totalPages", content.isEmpty() ? 0 : 1);
                    page.put("number", 0);
                    page.put("size", 20);
                    return page;
                });

        // Step 5: Poll for results with timeout
        Map<String, Object> firstResult = null;
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            ResponseEntity<Map> resultsResp = restTemplate.exchange(
                    baseUrl() + "/api/probe-results?targetId=" + targetId,
                    HttpMethod.GET,
                    authHeader(token),
                    Map.class);

            if (resultsResp.getStatusCode() == HttpStatus.OK) {
                Object content = resultsResp.getBody().get("content");
                if (content instanceof List<?> list && !list.isEmpty()) {
                    firstResult = (Map<String, Object>) list.get(0);
                    if (executionId.equals(firstResult.get("executionId"))) {
                        break;
                    }
                }
            }
            Thread.sleep(500);
        }

        // Step 6: Verify the result
        assertThat(firstResult).as("Result should be persisted within timeout").isNotNull();
        assertThat(firstResult.get("executionId")).isEqualTo(executionId);
        assertThat(firstResult.get("targetId")).isEqualTo(targetId);
        assertThat(firstResult.get("targetStatus")).isEqualTo("UP");
        assertThat(firstResult.get("httpStatusCode")).isEqualTo(200);
        assertThat(firstResult.get("durationMs")).isInstanceOf(Number.class);
        assertThat(((Number) firstResult.get("durationMs")).longValue()).isGreaterThanOrEqualTo(0);
        assertThat(firstResult.get("errorType")).isNull();
    }
}
