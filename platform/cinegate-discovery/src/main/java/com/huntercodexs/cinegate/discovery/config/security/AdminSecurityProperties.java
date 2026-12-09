package com.huntercodexs.cinegate.discovery.config.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Spec 039: the human user of the operator (Spring Boot Admin and Eureka dashboard) and the lock after failed logins.
 * The password is only kept as a BCrypt hash.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "cinegate.admin")
public class AdminSecurityProperties {

    private String username;

    /**
     * BCrypt hash of the password (never the password itself).
     */
    private String passwordHash;

    private int maxFailedAttempts = 5;

    private Duration failureWindow = Duration.ofMinutes(15);

    private Duration lockDuration = Duration.ofMinutes(15);
}
