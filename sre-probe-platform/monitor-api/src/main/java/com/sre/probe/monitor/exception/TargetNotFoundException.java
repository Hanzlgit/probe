package com.sre.probe.monitor.exception;

public class TargetNotFoundException extends RuntimeException {

    public TargetNotFoundException(String targetId) {
        super("Probe target not found: " + targetId);
    }
}
