package com.huntercodexs.cinegate.users.database.model;

import com.huntercodexs.cinegate.users.database.converter.CpfConverter;
import com.huntercodexs.cinegate.users.domain.AccountStatus;
import com.huntercodexs.cinegate.users.domain.Cpf;
import com.huntercodexs.cinegate.users.domain.PublicId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity(name = "users")
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(name = "uk_users_public_id", columnNames = "publicId"),
        @UniqueConstraint(name = "uk_users_email", columnNames = "email"),
        @UniqueConstraint(name = "uk_users_document", columnNames = "document")})
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /*Spec 025: the only id that leaves this database (routes, responses, other services, customer token)*/
    @Setter(AccessLevel.NONE)
    @Column(nullable = false, length = 36, updatable = false)
    private String publicId = PublicId.newId();

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 160)
    private String email;

    @Column(length = 20)
    private String phone;

    @Column
    private LocalDate birthDate;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    /*Spec 015: account of the user. Operator CRUD users are ACTIVE; self sign-up starts PENDING_VERIFICATION*/
    @Setter(AccessLevel.NONE)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, columnDefinition = "varchar(30) not null default 'ACTIVE'")
    private AccountStatus status = AccountStatus.ACTIVE;

    /*CPF, required on self sign-up (null for operator CRUD users created before spec 015)*/
    @Setter(AccessLevel.NONE)
    @Convert(converter = CpfConverter.class)
    @Column(length = 11)
    private Cpf document;

    @Setter(AccessLevel.NONE)
    @Column(length = 20)
    private String termsVersion;

    @Setter(AccessLevel.NONE)
    @Column
    private LocalDateTime termsAcceptedAt;

    @Setter(AccessLevel.NONE)
    @Column
    private LocalDateTime emailVerifiedAt;

    /*Spec 017: new e-mail waiting for the confirmation; the e-mail of the account stays the login until then*/
    @Setter(AccessLevel.NONE)
    @Column(length = 160)
    private String pendingEmail;

    /**
     * Self sign-up (spec 015): the account waits for the email verification. Personal data (name, email, phone,
     * birth date) is filled by the caller, as in the operator CRUD.
     */
    public static UserEntity pendingCustomer(Cpf document, String termsVersion, LocalDateTime now) {
        if (document == null || termsVersion == null || termsVersion.trim().isEmpty()) {
            throw new IllegalArgumentException("CPF and accepted terms are required");
        }
        UserEntity entity = new UserEntity();
        entity.status = AccountStatus.PENDING_VERIFICATION;
        entity.document = document;
        entity.termsVersion = termsVersion;
        entity.termsAcceptedAt = now;
        entity.createdAt = now;
        entity.updatedAt = now;
        return entity;
    }

    /**
     * New version of the terms of use accepted by the customer (spec 016, R10). Accepting the version already
     * accepted changes nothing (keeps the original date).
     */
    public void acceptTerms(String version, LocalDateTime now) {
        if (version == null || version.trim().isEmpty()) {
            throw new IllegalArgumentException("terms version is required");
        }
        if (version.equals(termsVersion)) {
            return;
        }
        termsVersion = version;
        termsAcceptedAt = now;
        updatedAt = now;
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    /*Spec 017: a new request replaces the previous one*/
    public void requestEmailChange(String newEmail, LocalDateTime now) {
        if (newEmail == null || newEmail.trim().isEmpty()) {
            throw new IllegalArgumentException("new email is required");
        }
        pendingEmail = newEmail;
        updatedAt = now;
    }

    public void cancelEmailChange(LocalDateTime now) {
        if (pendingEmail != null) {
            pendingEmail = null;
            updatedAt = now;
        }
    }

    /*Spec 017: the new e-mail was confirmed by its owner; the account (publicId) stays the same*/
    public void confirmEmailChange(String newEmail, LocalDateTime now) {
        email = newEmail;
        emailVerifiedAt = now;
        pendingEmail = null;
        updatedAt = now;
    }

    /*Email verified: the account becomes ACTIVE. Only from PENDING_VERIFICATION*/
    public void verifyEmail(LocalDateTime now) {
        if (status != AccountStatus.PENDING_VERIFICATION) {
            throw new IllegalStateException("Account is not pending verification");
        }
        status = AccountStatus.ACTIVE;
        emailVerifiedAt = now;
        updatedAt = now;
    }
}
