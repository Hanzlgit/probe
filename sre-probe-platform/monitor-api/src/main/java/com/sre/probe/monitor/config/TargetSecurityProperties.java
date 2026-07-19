package com.sre.probe.monitor.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "target.security")
public class TargetSecurityProperties {

    /** Maximum number of HTTP redirects to follow. */
    private int maxRedirects = 5;

    /** Allowed domain suffixes for probe target URLs. */
    private List<String> allowedDomains = List.of();

    public int getMaxRedirects() {
        return maxRedirects;
    }

    public void setMaxRedirects(int maxRedirects) {
        this.maxRedirects = maxRedirects;
    }

    public List<String> getAllowedDomains() {
        return allowedDomains;
    }

    public void setAllowedDomains(List<String> allowedDomains) {
        this.allowedDomains = allowedDomains;
    }
}
