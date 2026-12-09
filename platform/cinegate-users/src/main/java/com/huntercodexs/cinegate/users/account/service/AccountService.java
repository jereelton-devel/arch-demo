package com.huntercodexs.cinegate.users.account.service;

import com.huntercodexs.cinegate.users.account.client.AddressClient;
import com.huntercodexs.cinegate.users.account.client.CredentialClient;
import com.huntercodexs.cinegate.users.account.client.MailerClient;
import com.huntercodexs.cinegate.users.account.client.ShortLinkClient;
import com.huntercodexs.cinegate.users.account.dto.*;
import com.huntercodexs.cinegate.users.config.error.ApiError;
import com.huntercodexs.cinegate.users.config.error.ApiException;
import com.huntercodexs.cinegate.users.database.model.EmailVerificationEntity;
import com.huntercodexs.cinegate.users.database.model.UserEntity;
import com.huntercodexs.cinegate.users.database.repository.EmailVerificationRepository;
import com.huntercodexs.cinegate.users.database.repository.UserRepository;
import com.huntercodexs.cinegate.users.domain.Cpf;
import com.huntercodexs.cinegate.users.domain.PublicId;
import com.huntercodexs.cinegate.users.domain.VerificationToken;
import com.huntercodexs.cinegate.users.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Customer account (spec 015).
 * <p>
 * Sign-up is a saga without a distributed transaction: every step is committed on its own (USER-ADDRESSES and
 * MAILER read the user back from this service), and a failure in the address or the credential removes what was
 * created. A failure only in the email keeps the account: the resend fixes it.
 */
@Slf4j
@Service
public class AccountService {

    private final UserRepository users;
    private final EmailVerificationRepository verifications;
    private final TermsService terms;
    private final AddressClient addresses;
    private final CredentialClient credentials;
    private final MailerClient mailer;
    private final ShortLinkClient shortLinks;
    private final AccountMessages messages;
    private final Clock clock;
    private final Duration verificationTtl;
    private final Duration resendInterval;
    private final String verificationLink;

    public AccountService(UserRepository users, EmailVerificationRepository verifications, TermsService terms,
                          AddressClient addresses, CredentialClient credentials, MailerClient mailer,
                          ShortLinkClient shortLinks, AccountMessages messages, Clock clock,
                          @Value("${users.verification.ttl-hours}") long ttlHours,
                          @Value("${users.verification.resend-interval-seconds}") long resendIntervalSeconds,
                          @Value("${users.verification.link}") String verificationLink) {
        this.users = users;
        this.verifications = verifications;
        this.terms = terms;
        this.addresses = addresses;
        this.credentials = credentials;
        this.mailer = mailer;
        this.shortLinks = shortLinks;
        this.messages = messages;
        this.clock = clock;
        this.verificationTtl = Duration.ofHours(ttlHours);
        this.resendInterval = Duration.ofSeconds(resendIntervalSeconds);
        this.verificationLink = verificationLink;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    public AccountStatusDto signUp(SignUpRequestDto request) {
        if (!terms.isCurrent(request.getAcceptedTermsVersion())) {
            throw new ApiException(ApiError.TERMS_NOT_ACCEPTED);
        }
        Cpf document = Cpf.of(request.getDocument());
        String email = UserMapper.normalizeEmail(request.getEmail());
        if (users.findByEmail(email).isPresent()) {
            throw new ApiException(ApiError.EMAIL_ALREADY_EXISTS);
        }
        if (users.existsByDocument(document)) {
            throw new ApiException(ApiError.DOCUMENT_ALREADY_EXISTS);
        }

        UserEntity user = UserEntity.pendingCustomer(document, terms.version(), now());
        user.setName(request.getName().trim());
        user.setEmail(email);
        user.setPhone(request.getPhone());
        user.setBirthDate(request.getBirthDate());
        user = saveNew(user, email);

        String addressId;
        try {
            addressId = addresses.create(user.getPublicId(), request.getPostalCode(), request.getNumber(),
                    request.getComplement());
        } catch (RuntimeException e) {
            log.warn("Sign-up of user " + user.getPublicId() + " undone: address failed");
            users.deleteById(user.getId());
            throw e;
        }
        try {
            credentials.create(user.getPublicId(), email, request.getPassword());
        } catch (RuntimeException e) {
            log.warn("Sign-up of user " + user.getPublicId() + " undone: credential failed");
            addresses.delete(addressId);
            users.deleteById(user.getId());
            throw e;
        }

        sendVerification(user);
        log.info("Customer signed up: user " + user.getPublicId() + " (pending verification)");
        return new AccountStatusDto(user.getPublicId(), user.getEmail(), user.getStatus());
    }

    /*Email and CPF were checked, but a concurrent sign-up may win the unique keys*/
    private UserEntity saveNew(UserEntity user, String email) {
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(users.findByEmail(email).isPresent()
                    ? ApiError.EMAIL_ALREADY_EXISTS : ApiError.DOCUMENT_ALREADY_EXISTS);
        }
    }

    /**
     * Issues a new token (the open ones are invalidated) and emails it. Returns false when the email failed: the
     * account stays pending and the resend fixes it.
     */
    private boolean sendVerification(UserEntity user) {
        LocalDateTime now = now();
        for (EmailVerificationEntity open : verifications.findByUserIdAndUsedAtIsNull(user.getId())) {
            open.use(now);
            verifications.save(open);
        }
        VerificationToken token = VerificationToken.generate();
        verifications.save(EmailVerificationEntity.issue(user.getId(), token.hash(), now, verificationTtl));
        return mailer.send(user.getPublicId(), messages.subject("verification"), verificationBody(user, token));
    }

    /*spec 017 (R13): text in messages/account_pt_BR.properties*/
    private String verificationBody(UserEntity user, VerificationToken token) {
        Map<String, Object> values = new HashMap<>();
        values.put("name", user.getName());
        values.put("hours", verificationTtl.toHours());
        values.put("link", verificationUrl(token));
        values.put("token", token.value());
        return messages.body("verification", values);
    }

    /*spec 041: short link valid as long as the token; the long link when the shortener is not available (D6)*/
    private String verificationUrl(VerificationToken token) {
        String longUrl = verificationLink + token.value();
        return shortLinks.shorten(longUrl, verificationTtl).orElse(longUrl);
    }

    /**
     * Verifies the email: the credential is activated first (idempotent in the AUTHORIZATOR), so a failure there
     * changes nothing here and the same token can be used again.
     */
    @Transactional
    public AccountStatusDto verify(String rawToken) {
        VerificationToken token;
        try {
            token = VerificationToken.of(rawToken);
        } catch (IllegalArgumentException invalid) {
            throw new ApiException(ApiError.INVALID_VERIFICATION_TOKEN);
        }
        EmailVerificationEntity verification = verifications.findByTokenHash(token.hash())
                .orElseThrow(() -> new ApiException(ApiError.INVALID_VERIFICATION_TOKEN));
        UserEntity user = users.findById(verification.getUserId())
                .orElseThrow(() -> new ApiException(ApiError.INVALID_VERIFICATION_TOKEN));
        if (user.isActive()) {
            throw new ApiException(ApiError.ACCOUNT_ALREADY_VERIFIED);
        }
        LocalDateTime now = now();
        if (!verification.isUsable(now)) {
            throw new ApiException(ApiError.INVALID_VERIFICATION_TOKEN);
        }
        credentials.activate(user.getPublicId());
        verification.use(now);
        user.verifyEmail(now);
        verifications.save(verification);
        users.save(user);
        log.info("Customer email verified: user " + user.getPublicId());
        return new AccountStatusDto(user.getPublicId(), user.getEmail(), user.getStatus());
    }

    /**
     * Resend: always "accepted" for the caller (does not reveal whether the email has an account). Only pending
     * accounts get a new token, at most once per interval.
     */
    public void resend(String rawEmail) {
        Optional<UserEntity> found = users.findByEmail(UserMapper.normalizeEmail(rawEmail));
        if (!found.isPresent() || found.get().isActive()) {
            return;
        }
        UserEntity user = found.get();
        Optional<EmailVerificationEntity> latest = verifications.findFirstByUserIdOrderByCreatedAtDesc(user.getId());
        if (latest.isPresent() && now().isBefore(latest.get().getCreatedAt().plus(resendInterval))) {
            log.info("Verification resend ignored (interval): user " + user.getPublicId());
            return;
        }
        sendVerification(user);
    }

    @Transactional(readOnly = true)
    public AccountDto me(String customerHeader) {
        return toAccount(customer(customerHeader));
    }

    @Transactional
    public AccountDto updateMe(String customerHeader, ProfileRequestDto request) {
        UserEntity user = customer(customerHeader);
        user.setName(request.getName().trim());
        user.setPhone(request.getPhone());
        user.setBirthDate(request.getBirthDate());
        user.setUpdatedAt(now());
        return toAccount(users.save(user));
    }

    /**
     * The logged customer accepts the terms in force (spec 016, R10, D3: accounts of an older version only get a
     * notice, nothing is blocked). Another version -> 2003, as in the sign-up.
     */
    @Transactional
    public AccountDto acceptTerms(String customerHeader, TermsAcceptanceRequestDto request) {
        UserEntity user = customer(customerHeader);
        if (!terms.isCurrent(request.getAcceptedTermsVersion())) {
            throw new ApiException(ApiError.TERMS_NOT_ACCEPTED);
        }
        boolean changed = !terms.version().equals(user.getTermsVersion());
        user.acceptTerms(terms.version(), now());
        if (changed) {
            log.info("Terms " + terms.version() + " accepted: user " + user.getPublicId());
            user = users.save(user);
        }
        return toAccount(user);
    }

    /*X-Customer-Id is set only by the router (customer token on the app Access-Code)*/
    public UserEntity customer(String customerHeader) {
        if (customerHeader == null || !PublicId.isValid(customerHeader.trim())) {
            throw new ApiException(ApiError.CUSTOMER_REQUIRED);
        }
        return users.findByPublicId(customerHeader.trim())
                .orElseThrow(() -> new ApiException(ApiError.USER_NOT_FOUND));
    }

    public AccountDto toAccount(UserEntity user) {
        AccountDto dto = new AccountDto();
        dto.setUserId(user.getPublicId());
        dto.setName(user.getName());
        dto.setEmail(user.getEmail());
        dto.setPhone(user.getPhone());
        dto.setBirthDate(user.getBirthDate());
        dto.setDocument(user.getDocument() == null ? null : user.getDocument().masked());
        dto.setStatus(user.getStatus());
        dto.setTermsVersion(user.getTermsVersion());
        dto.setTermsUpdateAvailable(!terms.isCurrent(user.getTermsVersion()));
        dto.setEmailVerifiedAt(user.getEmailVerifiedAt());
        dto.setPendingEmail(user.getPendingEmail());
        return dto;
    }
}
