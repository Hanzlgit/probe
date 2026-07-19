package com.sre.probe.worker.service;

import com.sre.probe.worker.entity.ProbeResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.ConnectException;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;

@Service
public class ProbeExecutionService {

    private static final Logger log = LoggerFactory.getLogger(ProbeExecutionService.class);

    public static final String TARGET_UP = "UP";
    public static final String TARGET_DOWN = "DOWN";
    public static final String TARGET_ERROR = "ERROR";

    private final HttpClient httpClient;

    public ProbeExecutionService() {
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    /**
     * Execute an HTTP GET probe and populate the result entity in place.
     */
    public void execute(ProbeResult result) {
        result.setStartTime(Instant.now());

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(result.getTargetUrl()))
                    .timeout(Duration.ofMillis(result.getTimeoutMillis()))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString());

            result.setEndTime(Instant.now());
            result.setHttpStatusCode(response.statusCode());

            if (isExpectedStatus(result, response.statusCode())) {
                result.setTargetStatus(TARGET_UP);
            } else {
                result.setTargetStatus(TARGET_DOWN);
            }

        } catch (HttpTimeoutException e) {
            finishWithError(result, "TIMEOUT");
        } catch (ConnectException e) {
            finishWithError(result, "CONNECTION_REFUSED");
        } catch (UnknownHostException e) {
            finishWithError(result, "UNKNOWN_HOST");
        } catch (Exception e) {
            finishWithError(result, "UNKNOWN");
            log.error("Unexpected error probing {}: {}", sanitize(result.getTargetUrl()), e.getMessage());
        }

        result.setDurationMs(
                Duration.between(result.getStartTime(), result.getEndTime()).toMillis());
    }

    private void finishWithError(ProbeResult result, String errorType) {
        result.setEndTime(Instant.now());
        result.setTargetStatus(TARGET_ERROR);
        result.setErrorType(errorType);
    }

    private boolean isExpectedStatus(ProbeResult result, int httpStatus) {
        return httpStatus >= result.getExpectedStatusMin()
                && httpStatus <= result.getExpectedStatusMax();
    }

    private static String sanitize(String url) {
        if (url == null) return null;
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            String path = uri.getPath();
            if (scheme == null || host == null) return "<malformed>";
            return scheme + "://" + host + (path != null ? path : "");
        } catch (Exception e) {
            return "<malformed>";
        }
    }
}
