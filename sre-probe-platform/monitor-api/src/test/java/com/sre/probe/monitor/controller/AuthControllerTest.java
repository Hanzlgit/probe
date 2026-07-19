package com.sre.probe.monitor.controller;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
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

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthControllerTest {

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();
    private static final String TEST_USERNAME = "admin";
    private static final String TEST_PASSWORD = "admin123";
    private static final String PASSWORD_HASH = ENCODER.encode(TEST_PASSWORD);
    private static final String TEST_SECRET = "test-secret-key-for-jwt-signing-256-bit!!";
    private static final SecretKey SIGNING_KEY = Keys.hmacShaKeyFor(
            TEST_SECRET.getBytes(StandardCharsets.UTF_8));

    @LocalServerPort
    private int port;

    private RestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        restTemplate = new RestTemplate(new BufferingClientHttpRequestFactory(
                new JdkClientHttpRequestFactory()));
        restTemplate.setErrorHandler(new DefaultResponseErrorHandler() {
            @Override
            public boolean hasError(org.springframework.http.client.ClientHttpResponse response) {
                return false; // Let the test handle all status codes
            }
        });
    }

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
    }

    // ── Seam 1: Login success ──────────────────────────────────────────────

    @Test
    void loginSuccessReturnsJwtToken() {
        Map<String, String> body = Map.of("username", TEST_USERNAME, "password", TEST_PASSWORD);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                "http://localhost:" + port + "/api/auth/login", request, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("token")).isNotNull();
        assertThat(response.getBody().get("token").toString()).isNotEmpty();
    }

    // ── Seam 2: Login failure — wrong password ──────────────────────────────

    @Test
    void loginWithWrongPasswordReturns401() {
        Map<String, String> body = Map.of("username", TEST_USERNAME, "password", "wrong-password");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                "http://localhost:" + port + "/api/auth/login", request, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        // Must not leak whether the username exists or the password was wrong
        assertThat(response.getBody().get("error").toString()).isEqualTo("Invalid credentials");
    }

    // ── Seam 3: Login failure — unknown user ────────────────────────────────

    @Test
    void loginWithUnknownUserReturns401() {
        Map<String, String> body = Map.of("username", "nonexistent", "password", TEST_PASSWORD);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                "http://localhost:" + port + "/api/auth/login", request, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        // Same generic message — must not reveal that the user doesn't exist
        assertThat(response.getBody().get("error").toString()).isEqualTo("Invalid credentials");
    }

    // ── Missing fields ──────────────────────────────────────────────────────

    @Test
    void loginWithMissingFieldsReturns400() {
        Map<String, String> body = Map.of("username", ""); // missing password
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                "http://localhost:" + port + "/api/auth/login", request, Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // ── Helper methods ──────────────────────────────────────────────────────

    private String obtainToken() {
        Map<String, String> body = Map.of("username", TEST_USERNAME, "password", TEST_PASSWORD);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "http://localhost:" + port + "/api/auth/login", request, Map.class);
        return response.getBody().get("token").toString();
    }

    private HttpEntity<Void> authHeader(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(headers);
    }

    private String createExpiredToken() {
        Date now = new Date();
        return Jwts.builder()
                .subject(TEST_USERNAME)
                .issuedAt(new Date(now.getTime() - 60_000))
                .expiration(new Date(now.getTime() - 30_000))
                .signWith(SIGNING_KEY)
                .compact();
    }

    private String createTamperedToken() {
        String validToken = obtainToken();
        // Change the last character to tamper the signature
        return validToken.substring(0, validToken.length() - 1)
                + (validToken.charAt(validToken.length() - 1) == 'A' ? 'B' : 'A');
    }

    // ── Seam 4: Protected endpoint with valid JWT ──────────────────────────

    @Test
    void meEndpointWithValidTokenReturnsUsername() {
        String token = obtainToken();

        ResponseEntity<Map> response = restTemplate.exchange(
                "http://localhost:" + port + "/api/auth/me",
                HttpMethod.GET,
                authHeader(token),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("username")).isEqualTo(TEST_USERNAME);
    }

    // ── Seam 5: Missing JWT → 401 ──────────────────────────────────────────

    @Test
    void meEndpointWithoutTokenReturns401() {
        ResponseEntity<Map> response = restTemplate.exchange(
                "http://localhost:" + port + "/api/auth/me",
                HttpMethod.GET,
                HttpEntity.EMPTY,
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ── Seam 6: Expired JWT → 401 ──────────────────────────────────────────

    @Test
    void meEndpointWithExpiredTokenReturns401() {
        String expiredToken = createExpiredToken();

        ResponseEntity<Map> response = restTemplate.exchange(
                "http://localhost:" + port + "/api/auth/me",
                HttpMethod.GET,
                authHeader(expiredToken),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ── Seam 7: Tampered signature → 401 ───────────────────────────────────

    @Test
    void meEndpointWithTamperedTokenReturns401() {
        String tamperedToken = createTamperedToken();

        ResponseEntity<Map> response = restTemplate.exchange(
                "http://localhost:" + port + "/api/auth/me",
                HttpMethod.GET,
                authHeader(tamperedToken),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ── Seam 8: Malformed token → 401 ──────────────────────────────────────

    @Test
    void meEndpointWithMalformedTokenReturns401() {
        String malformedToken = "not-a-valid-jwt-at-all";

        ResponseEntity<Map> response = restTemplate.exchange(
                "http://localhost:" + port + "/api/auth/me",
                HttpMethod.GET,
                authHeader(malformedToken),
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ── Seam 9: Arbitrary protected path without token → 401 ───────────────

    @Test
    void protectedEndpointWithoutTokenReturns401() {
        ResponseEntity<Map> response = restTemplate.exchange(
                "http://localhost:" + port + "/api/probe-targets",
                HttpMethod.GET,
                HttpEntity.EMPTY,
                Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
