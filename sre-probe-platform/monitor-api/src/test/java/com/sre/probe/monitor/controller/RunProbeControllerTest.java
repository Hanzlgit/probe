package com.sre.probe.monitor.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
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

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RunProbeControllerTest {

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();
    private static final String TEST_USERNAME = "admin";
    private static final String TEST_PASSWORD = "admin123";
    private static final String PASSWORD_HASH = ENCODER.encode(TEST_PASSWORD);
    private static final String TEST_SECRET = "test-secret-key-for-jwt-signing-256-bit!!";

    @MockBean
    private RabbitTemplate rabbitTemplate;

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
        registry.add("target.security.allowed-domains[0]", () -> "example.com");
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

    private HttpEntity<Void> authHeader(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(headers);
    }

    private HttpEntity<?> authRequest(String token, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private String createTargetAndGetId(String token, String name, String url) {
        Map<String, Object> body = Map.of(
                "name", name,
                "url", url,
                "intervalSeconds", 30,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );
        ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, body),
                Map.class);
        return response.getBody().get("targetId").toString();
    }

    // ── S1: Run now — happy path ──────────────────────────────────────────

    @Test
    void runNowReturns202WithExecutionId() {
        String token = obtainToken();
        String targetId = createTargetAndGetId(token, "Run test", "https://example.com/health");

        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/" + targetId + "/run",
                HttpMethod.POST,
                authHeader(token),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("executionId")).isNotNull();
        assertThat(response.getBody().get("executionId").toString()).isNotEmpty();
        assertThat(response.getBody().get("targetId")).isEqualTo(targetId);
        assertThat(response.getBody().get("status")).isEqualTo("ACCEPTED");
    }

    // ── S2a: Run now — target not found ───────────────────────────────────

    @Test
    void runNowWithNonExistentTargetReturns404() {
        String token = obtainToken();

        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/non-existent-id/run",
                HttpMethod.POST,
                authHeader(token),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ── S2b: Run now — without JWT ────────────────────────────────────────

    @Test
    void runNowWithoutTokenReturns401() {
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/some-id/run",
                HttpMethod.POST,
                HttpEntity.EMPTY,
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
