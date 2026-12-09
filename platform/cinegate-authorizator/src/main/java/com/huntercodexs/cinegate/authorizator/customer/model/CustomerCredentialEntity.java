package com.huntercodexs.cinegate.authorizator.customer.model;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Login credential of an end customer (spec 015). The personal data lives in CINEGATE-USERS; here only the email
 * (login), the BCrypt hash and the login state. The OAuth2 principal of the customer is "customer:{userId}".
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "customer_credentials")
@Table(name = "customer_credentials", uniqueConstraints = {
        @UniqueConstraint(name = "uk_customer_credentials_user", columnNames = "userId"),
        @UniqueConstraint(name = "uk_customer_credentials_email", columnNames = "email")})
public class CustomerCredentialEntity {

    public static final String PRINCIPAL_PREFIX = "customer:";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /*public id of the user in CINEGATE-USERS (spec 025)*/
    @Column(nullable = false, length = 36)
    private String userId;

    @Column(nullable = false, length = 160)
    private String email;

    @Column(nullable = false, length = 60)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CustomerStatus status;

    @Column(nullable = false)
    private int failedAttempts;

    @Column
    private LocalDateTime lockedUntil;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public static CustomerCredentialEntity pending(String userId, String email, String passwordHash, LocalDateTime now) {
        CustomerCredentialEntity entity = new CustomerCredentialEntity();
        entity.userId = userId;
        entity.email = normalizeEmail(email);
        entity.password = passwordHash;
        entity.status = CustomerStatus.PENDING_VERIFICATION;
        entity.createdAt = truncate(now);
        entity.updatedAt = entity.createdAt;
        return entity;
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }

    public static String principalOf(String userId) {
        return PRINCIPAL_PREFIX + userId;
    }

    public String principal() {
        return principalOf(userId);
    }

    public boolean isActive() {
        return status == CustomerStatus.ACTIVE;
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    /*Idempotent: an active credential stays as it is*/
    public void activate(LocalDateTime now) {
        if (status != CustomerStatus.ACTIVE) {
            status = CustomerStatus.ACTIVE;
            updatedAt = truncate(now);
        }
    }

    /*Wrong password: after maxAttempts the login is locked for lockMinutes and the counter starts again*/
    public void registerFailure(LocalDateTime now, int maxAttempts, int lockMinutes) {
        failedAttempts++;
        if (failedAttempts >= maxAttempts) {
            lockedUntil = truncate(now).plusMinutes(lockMinutes);
            failedAttempts = 0;
        }
        updatedAt = truncate(now);
    }

    public void registerSuccess(LocalDateTime now) {
        if (failedAttempts != 0 || lockedUntil != null) {
            failedAttempts = 0;
            lockedUntil = null;
            updatedAt = truncate(now);
        }
    }

    /*Spec 017: new password (reset or change); a new password also ends the lock*/
    public void changePassword(String passwordHash, LocalDateTime now) {
        password = passwordHash;
        failedAttempts = 0;
        lockedUntil = null;
        updatedAt = truncate(now);
    }

    /*Spec 017: the login changes, the owner (userId) does not*/
    public void changeEmail(String newEmail, LocalDateTime now) {
        email = normalizeEmail(newEmail);
        updatedAt = truncate(now);
    }

    private static LocalDateTime truncate(LocalDateTime value) {
        return value.truncatedTo(ChronoUnit.SECONDS);
    }
}
