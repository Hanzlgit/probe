package com.sre.probe.monitor.service;

import com.sre.probe.monitor.config.TargetSecurityProperties;
import org.springframework.stereotype.Component;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;

@Component
public class UrlValidator {

    private final TargetSecurityProperties properties;

    public UrlValidator(TargetSecurityProperties properties) {
        this.properties = properties;
    }

    /**
     * Validate a probe target URL against all security rules.
     *
     * @throws IllegalArgumentException if the URL fails any check
     */
    public void validate(String url) {
        URI uri = parseUri(url);
        checkProtocol(uri);
        checkNoCredentials(uri);
        checkDomainWhitelist(uri);
    }

    private URI parseUri(String url) {
        try {
            URI uri = new URI(url);
            // Ensure it has a host (not a relative or opaque URI)
            if (uri.getHost() == null) {
                throw new IllegalArgumentException("URL must have a host: " + sanitize(url));
            }
            return uri;
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid URL: " + sanitize(url));
        }
    }

    private void checkProtocol(URI uri) {
        String scheme = uri.getScheme();
        if (scheme == null || (!scheme.equals("http") && !scheme.equals("https"))) {
            throw new IllegalArgumentException(
                    "Only HTTP and HTTPS protocols are allowed, got: " +
                    (scheme == null ? "null" : scheme));
        }
    }

    private void checkNoCredentials(URI uri) {
        String userInfo = uri.getRawUserInfo();
        if (userInfo != null && !userInfo.isEmpty()) {
            throw new IllegalArgumentException(
                    "URL must not contain credentials (username:password)");
        }
    }

    private void checkDomainWhitelist(URI uri) {
        if (properties.getAllowedDomains() == null || properties.getAllowedDomains().isEmpty()) {
            return; // No whitelist configured — allow all domains
        }
        String host = uri.getHost().toLowerCase();
        for (String allowed : properties.getAllowedDomains()) {
            if (host.equals(allowed.toLowerCase()) || host.endsWith("." + allowed.toLowerCase())) {
                return;
            }
        }
        throw new IllegalArgumentException(
                "Domain not in allowed whitelist: " + host);
    }

    /**
     * Sanitize URL for safe logging — strip query string to avoid leaking sensitive params.
     */
    static String sanitize(String url) {
        if (url == null) return null;
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            String path = uri.getPath();
            if (scheme == null || host == null) return "<malformed>";
            int port = uri.getPort();
            String authority = port == -1 ? host : host + ":" + port;
            return scheme + "://" + authority + (path != null ? path : "");
        } catch (URISyntaxException e) {
            return "<malformed>";
        }
    }
}
