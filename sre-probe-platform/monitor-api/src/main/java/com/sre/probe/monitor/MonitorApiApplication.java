package com.sre.probe.monitor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MonitorApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(MonitorApiApplication.class, args);
    }
}
