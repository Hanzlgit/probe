package com.sre.probe.monitor.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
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
class ProbeTargetControllerTest {

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();
    private static final String TEST_USERNAME = "admin";
    private static final String TEST_PASSWORD = "admin123";
    private static final String PASSWORD_HASH = ENCODER.encode(TEST_PASSWORD);
    private static final String TEST_SECRET = "test-secret-key-for-jwt-signing-256-bit!!";

    @LocalServerPort
    private int port;

    private RestTemplate restTemplate;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("auth.admin.username", () -> TEST_USERNAME);
        registry.add("auth.admin.password-hash", () -> PASSWORD_HASH);
        registry.add("auth.jwt.secret", () -> TEST_SECRET);
        registry.add("auth.jwt.expiration-minutes", () -> "30");
        // H2 in MySQL compatibility mode for local testing
        registry.add("spring.datasource.url",
                () -> "jdbc:h2:mem:monitor_api;MODE=MySQL;DATABASE_TO_LOWER=TRUE");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect",
                () -> "org.hibernate.dialect.H2Dialect");
        registry.add("target.security.allowed-domains[0]", () -> "example.com");
        registry.add("target.security.allowed-domains[1]", () -> "httpbin.org");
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

    // ── Seam 1: Create target (happy path) ─────────────────────────────────

    @Test
    void createTargetReturnsCreatedWithTargetId() {
        String token = obtainToken();
        Map<String, Object> body = Map.of(
                "name", "Example HTTP check",
                "url", "https://example.com/health",
                "intervalSeconds", 30,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );

        ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, body),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("targetId")).isNotNull();
        assertThat(response.getBody().get("targetId").toString()).isNotEmpty();
        assertThat(response.getBody().get("name")).isEqualTo("Example HTTP check");
        assertThat(response.getBody().get("url")).isEqualTo("https://example.com/health");
        assertThat(response.getBody().get("intervalSeconds")).isEqualTo(30);
        assertThat(response.getBody().get("timeoutMillis")).isEqualTo(2000);
        assertThat(response.getBody().get("expectedStatusMin")).isEqualTo(200);
        assertThat(response.getBody().get("expectedStatusMax")).isEqualTo(299);
        assertThat(response.getBody().get("enabled")).isEqualTo(true);
    }

    // ── Seam 1b: Create with validation errors ────────────────────────────

    @Test
    void createTargetWithoutNameReturns400() {
        String token = obtainToken();
        Map<String, Object> body = Map.of(
                "url", "https://example.com/health",
                "intervalSeconds", 30,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );

        ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, body),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createTargetWithNegativeIntervalReturns400() {
        String token = obtainToken();
        Map<String, Object> body = Map.of(
                "name", "Bad interval",
                "url", "https://example.com/health",
                "intervalSeconds", -1,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );

        ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, body),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // ── JWT protection on target endpoints ─────────────────────────────────

    @Test
    void createTargetWithoutTokenReturns401() {
        Map<String, Object> body = Map.of(
                "name", "Test",
                "url", "https://example.com/health",
                "intervalSeconds", 30,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets", request, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ── Seam 2: List targets ──────────────────────────────────────────────

    @Test
    void listTargetsReturnsTargets() {
        String token = obtainToken();

        // Create a target first
        Map<String, Object> body = Map.of(
                "name", "Target for list",
                "url", "https://example.com/api",
                "intervalSeconds", 60,
                "timeoutMillis", 5000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );
        restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, body),
                Map.class);

        // List
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets",
                org.springframework.http.HttpMethod.GET,
                authHeader(token),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        // Should be an array or page response
        Object content = response.getBody().get("content");
        if (content instanceof java.util.List<?> list) {
            assertThat(list).isNotEmpty();
        }
    }

    @Test
    void listTargetsWithoutTokenReturns401() {
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets",
                org.springframework.http.HttpMethod.GET,
                HttpEntity.EMPTY,
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ── Seam 3: Get single target ─────────────────────────────────────────

    @Test
    void getTargetByIdReturnsTarget() {
        String token = obtainToken();

        // Create a target
        Map<String, Object> body = Map.of(
                "name", "Target for get",
                "url", "https://example.com/status",
                "intervalSeconds", 120,
                "timeoutMillis", 3000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );
        ResponseEntity<Map> createResp = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, body),
                Map.class);
        String targetId = createResp.getBody().get("targetId").toString();

        // Get by ID
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/" + targetId,
                org.springframework.http.HttpMethod.GET,
                authHeader(token),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("targetId")).isEqualTo(targetId);
        assertThat(response.getBody().get("name")).isEqualTo("Target for get");
    }

    @Test
    void getTargetByNonExistentIdReturns404() {
        String token = obtainToken();

        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/non-existent-id",
                org.springframework.http.HttpMethod.GET,
                authHeader(token),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ── Seam 4: Edit target ───────────────────────────────────────────────

    @Test
    void editTargetUpdatesFields() {
        String token = obtainToken();

        // Create
        Map<String, Object> createBody = Map.of(
                "name", "Original name",
                "url", "https://example.com/original",
                "intervalSeconds", 30,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );
        ResponseEntity<Map> createResp = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, createBody),
                Map.class);
        String targetId = createResp.getBody().get("targetId").toString();

        // Edit
        Map<String, Object> editBody = Map.of(
                "name", "Updated name",
                "url", "https://example.com/updated",
                "intervalSeconds", 60,
                "timeoutMillis", 5000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/" + targetId,
                org.springframework.http.HttpMethod.PUT,
                authRequest(token, editBody),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("targetId")).isEqualTo(targetId);
        assertThat(response.getBody().get("name")).isEqualTo("Updated name");
        assertThat(response.getBody().get("url")).isEqualTo("https://example.com/updated");
        assertThat(response.getBody().get("intervalSeconds")).isEqualTo(60);
        assertThat(response.getBody().get("timeoutMillis")).isEqualTo(5000);
    }

    @Test
    void editNonExistentTargetReturns404() {
        String token = obtainToken();
        Map<String, Object> editBody = Map.of(
                "name", "Updated name",
                "url", "https://example.com/updated",
                "intervalSeconds", 60,
                "timeoutMillis", 5000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );

        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/non-existent-id",
                org.springframework.http.HttpMethod.PUT,
                authRequest(token, editBody),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ── Seam 5: Toggle enable/disable ─────────────────────────────────────

    @Test
    void disableTargetSetsEnabledFalse() {
        String token = obtainToken();

        // Create
        Map<String, Object> createBody = Map.of(
                "name", "Target to disable",
                "url", "https://example.com/toggle",
                "intervalSeconds", 30,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );
        ResponseEntity<Map> createResp = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, createBody),
                Map.class);
        String targetId = createResp.getBody().get("targetId").toString();

        // Disable
        Map<String, Object> toggleBody = Map.of("enabled", false);
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/" + targetId + "/enable",
                org.springframework.http.HttpMethod.PATCH,
                authRequest(token, toggleBody),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("enabled")).isEqualTo(false);

        // Verify via GET
        ResponseEntity<Map> getResp = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/" + targetId,
                org.springframework.http.HttpMethod.GET,
                authHeader(token),
                Map.class);
        assertThat(getResp.getBody().get("enabled")).isEqualTo(false);
    }

    @Test
    void enableDisabledTargetSetsEnabledTrue() {
        String token = obtainToken();

        // Create
        Map<String, Object> createBody = Map.of(
                "name", "Target to re-enable",
                "url", "https://example.com/re-enable",
                "intervalSeconds", 30,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );
        ResponseEntity<Map> createResp = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, createBody),
                Map.class);
        String targetId = createResp.getBody().get("targetId").toString();

        // Disable first
        Map<String, Object> disableBody = Map.of("enabled", false);
        restTemplate.exchange(
                baseUrl() + "/api/probe-targets/" + targetId + "/enable",
                org.springframework.http.HttpMethod.PATCH,
                authRequest(token, disableBody),
                Map.class);

        // Re-enable
        Map<String, Object> enableBody = Map.of("enabled", true);
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/" + targetId + "/enable",
                org.springframework.http.HttpMethod.PATCH,
                authRequest(token, enableBody),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("enabled")).isEqualTo(true);
    }

    // ── Seam 6: Delete target ─────────────────────────────────────────────

    @Test
    void deleteTargetRemovesTarget() {
        String token = obtainToken();

        // Create
        Map<String, Object> createBody = Map.of(
                "name", "Target to delete",
                "url", "https://example.com/delete-me",
                "intervalSeconds", 30,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );
        ResponseEntity<Map> createResp = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, createBody),
                Map.class);
        String targetId = createResp.getBody().get("targetId").toString();

        // Delete
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/" + targetId,
                org.springframework.http.HttpMethod.DELETE,
                authHeader(token),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        // Verify gone
        ResponseEntity<Map> getResp = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/" + targetId,
                org.springframework.http.HttpMethod.GET,
                authHeader(token),
                Map.class);
        assertThat(getResp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteNonExistentTargetReturns404() {
        String token = obtainToken();

        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/api/probe-targets/non-existent-id",
                org.springframework.http.HttpMethod.DELETE,
                authHeader(token),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ── Seam 8: URL security validation ───────────────────────────────────

    @Test
    void createTargetWithFtpProtocolReturns400() {
        String token = obtainToken();
        Map<String, Object> body = Map.of(
                "name", "FTP target",
                "url", "ftp://example.com/file",
                "intervalSeconds", 30,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );

        ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, body),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createTargetWithCredentialsInUrlReturns400() {
        String token = obtainToken();
        Map<String, Object> body = Map.of(
                "name", "Credential URL",
                "url", "https://user:password@example.com/health",
                "intervalSeconds", 30,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );

        ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, body),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createTargetWithNonWhitelistedDomainReturns400() {
        String token = obtainToken();
        Map<String, Object> body = Map.of(
                "name", "Non-whitelisted domain",
                "url", "https://evil.attacker.com/health",
                "intervalSeconds", 30,
                "timeoutMillis", 2000,
                "expectedStatusMin", 200,
                "expectedStatusMax", 299
        );

        ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl() + "/api/probe-targets",
                authRequest(token, body),
                Map.class);

        // With whitelist enabled, this should be rejected
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
