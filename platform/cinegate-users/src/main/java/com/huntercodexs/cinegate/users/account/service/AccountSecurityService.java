package com.huntercodexs.cinegate.users.account.service;

import com.huntercodexs.cinegate.users.account.client.CredentialClient;
import com.huntercodexs.cinegate.users.account.client.MailerClient;
import com.huntercodexs.cinegate.users.account.client.ShortLinkClient;
import com.huntercodexs.cinegate.users.account.dto.AccountDto;
import com.huntercodexs.cinegate.users.account.dto.EmailDto;
import com.huntercodexs.cinegate.users.config.error.ApiError;
import com.huntercodexs.cinegate.users.config.error.ApiException;
import com.huntercodexs.cinegate.users.database.model.AccountTokenEntity;
import com.huntercodexs.cinegate.users.database.model.UserEntity;
import com.huntercodexs.cinegate.users.database.repository.AccountTokenRepository;
import com.huntercodexs.cinegate.users.database.repository.UserRepository;
import com.huntercodexs.cinegate.users.domain.AccountTokenPurpose;
import com.huntercodexs.cinegate.users.domain.VerificationToken;
import com.huntercodexs.cinegate.users.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Self-service of the account (spec 017, step 1): password reset, password change and e-mail change.
 * <p>
 * The owner of the account is the userId (public id): the e-mail is only the login and the contact. Changing the
 * e-mail changes the login in CINEGATE-AUTHORIZATOR first and then the account here; nothing else of the account
 * (orders, addresses, sessions) is touched. No distributed transaction: every remote call is idempotent and done
 * before the local change, so a failure leaves this service as it was and the same link can be used again.
 */
@Slf4j
@Service
public class AccountSecurityService {

    private final UserRepository users;
    private final AccountTokenRepository tokens;
    private final AccountService accounts;
    private final CredentialClient credentials;
    private final MailerClient mailer;
    private final ShortLinkClient shortLinks;
    private final AccountMessages messages;
    private final Clock clock;
    private final Duration resetTtl;
    private final Duration resetInterval;
    private final String resetLink;
    private final Duration emailChangeTtl;
    private final String emailChangeLink;

    public AccountSecurityService(UserRepository users, AccountTokenRepository tokens, AccountService accounts,
                                  CredentialClient credentials, MailerClient mailer, ShortLinkClient shortLinks,
                                  AccountMessages messages, Clock clock,
                                  @Value("${users.password-reset.ttl-minutes:60}") long resetTtlMinutes,
                                  @Value("${users.password-reset.resend-interval-seconds:60}") long resetIntervalSeconds,
                                  @Value("${users.password-reset.link}") String resetLink,
                                  @Value("${users.email-change.ttl-hours:24}") long emailChangeTtlHours,
                                  @Value("${users.email-change.link}") String emailChangeLink) {
        this.users = users;
        this.tokens = tokens;
        this.accounts = accounts;
        this.credentials = credentials;
        this.mailer = mailer;
        this.shortLinks = shortLinks;
        this.messages = messages;
        this.clock = clock;
        this.resetTtl = Duration.ofMinutes(resetTtlMinutes);
        this.resetInterval = Duration.ofSeconds(resetIntervalSeconds);
        this.resetLink = resetLink;
        this.emailChangeTtl = Duration.ofHours(emailChangeTtlHours);
        this.emailChangeLink = emailChangeLink;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    /* ---------- password reset (anonymous) ---------- */

    /**
     * R1: always "accepted" for the caller (does not reveal whether the e-mail has an account). Only an active
     * customer account (has a login credential) gets the link, at most once per interval.
     */
    public void forgotPassword(String rawEmail) {
        Optional<UserEntity> found = users.findByEmail(UserMapper.normalizeEmail(rawEmail));
        if (!found.isPresent() || !found.get().isActive() || found.get().getDocument() == null) {
            return;
        }
        UserEntity user = found.get();
        Optional<AccountTokenEntity> latest = tokens.findFirstByUserIdAndPurposeOrderByCreatedAtDesc(
                user.getId(), AccountTokenPurpose.PASSWORD_RESET);
        if (latest.isPresent() && now().isBefore(latest.get().getCreatedAt().plus(resetInterval))) {
            log.info("Password reset ignored (interval): user " + user.getPublicId());
            return;
        }
        VerificationToken token = issue(user, AccountTokenPurpose.PASSWORD_RESET, null, resetTtl);
        Map<String, Object> values = values(user, token, link(resetLink, token, resetTtl));
        values.put("minutes", resetTtl.toMinutes());
        mailer.send(user.getPublicId(), messages.subject("password-reset"), messages.body("password-reset", values));
        log.info("Password reset requested: user " + user.getPublicId());
    }

    /** R2: new password by the link; every session of the customer ends (AUTHORIZATOR). */
    public void resetPassword(String rawToken, String newPassword) {
        AccountTokenEntity token = usableToken(rawToken, AccountTokenPurpose.PASSWORD_RESET);
        UserEntity user = users.findById(token.getUserId())
                .orElseThrow(() -> new ApiException(ApiError.INVALID_ACCOUNT_TOKEN));
        credentials.changePassword(user.getPublicId(), newPassword);
        token.use(now());
        tokens.save(token);
        notifyPasswordChanged(user);
        log.info("Password reset: user " + user.getPublicId());
    }

    /* ---------- password change (logged customer) ---------- */

    /** R3: the current password is checked by the AUTHORIZATOR (wrong attempts count towards the lock). */
    public void changePassword(String customerHeader, String currentPassword, String newPassword) {
        UserEntity user = accounts.customer(customerHeader);
        credentials.checkPassword(user.getPublicId(), currentPassword);
        if (currentPassword.equals(newPassword)) {
            throw new ApiException(ApiError.SAME_PASSWORD);
        }
        credentials.changePassword(user.getPublicId(), newPassword);
        notifyPasswordChanged(user);
        log.info("Password changed: user " + user.getPublicId());
    }

    private void notifyPasswordChanged(UserEntity user) {
        Map<String, Object> values = new HashMap<>();
        values.put("name", user.getName());
        mailer.send(user.getPublicId(), messages.subject("password-changed"), messages.body("password-changed", values));
    }

    /* ---------- e-mail change ---------- */

    /**
     * R4: the new e-mail waits for the confirmation by its owner (link sent to it); the current e-mail stays the
     * login. Not transactional: the pending e-mail is committed before the MAILER reads it back from this service.
     */
    public AccountDto requestEmailChange(String customerHeader, String rawNewEmail, String currentPassword) {
        UserEntity user = accounts.customer(customerHeader);
        String newEmail = UserMapper.normalizeEmail(rawNewEmail);
        if (newEmail.equals(user.getEmail())) {
            throw new ApiException(ApiError.SAME_EMAIL);
        }
        credentials.checkPassword(user.getPublicId(), currentPassword);
        if (users.findByEmail(newEmail).isPresent()) {
            throw new ApiException(ApiError.EMAIL_ALREADY_EXISTS);
        }
        user.requestEmailChange(newEmail, now());
        user = users.saveAndFlush(user);
        VerificationToken token = issue(user, AccountTokenPurpose.EMAIL_CHANGE, newEmail, emailChangeTtl);
        Map<String, Object> values = values(user, token, link(emailChangeLink, token, emailChangeTtl));
        values.put("hours", emailChangeTtl.toHours());
        mailer.sendToPendingEmail(user.getPublicId(), messages.subject("email-change"),
                messages.body("email-change", values));
        log.info("E-mail change requested: user " + user.getPublicId());
        return accounts.toAccount(user);
    }

    /** R7: cancels the pending e-mail; its links stop working. */
    public AccountDto cancelEmailChange(String customerHeader) {
        UserEntity user = accounts.customer(customerHeader);
        invalidateOpen(user, AccountTokenPurpose.EMAIL_CHANGE);
        if (user.getPendingEmail() != null) {
            user.cancelEmailChange(now());
            user = users.save(user);
            log.info("E-mail change canceled: user " + user.getPublicId());
        }
        return accounts.toAccount(user);
    }

    /**
     * R5 and R6: the login changes in the AUTHORIZATOR first (idempotent), then the account here. The owner (userId),
     * the orders, the addresses and the sessions stay the same. The old address is told before the account changes,
     * because the MAILER resolves the address of the account here.
     */
    public EmailDto confirmEmailChange(String rawToken) {
        AccountTokenEntity token = usableToken(rawToken, AccountTokenPurpose.EMAIL_CHANGE);
        UserEntity user = users.findById(token.getUserId())
                .orElseThrow(() -> new ApiException(ApiError.INVALID_ACCOUNT_TOKEN));
        String newEmail = token.getNewEmail();
        if (!newEmail.equals(user.getPendingEmail())) {
            throw new ApiException(ApiError.INVALID_ACCOUNT_TOKEN);
        }
        Optional<UserEntity> holder = users.findByEmail(newEmail);
        if (holder.isPresent() && !holder.get().getId().equals(user.getId())) {
            throw new ApiException(ApiError.EMAIL_ALREADY_EXISTS);
        }
        credentials.changeEmail(user.getPublicId(), newEmail);

        Map<String, Object> values = new HashMap<>();
        values.put("name", user.getName());
        values.put("newEmail", mask(newEmail));
        mailer.send(user.getPublicId(), messages.subject("email-changed"), messages.body("email-changed", values));

        LocalDateTime now = now();
        user.confirmEmailChange(newEmail, now);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException taken) {
            throw new ApiException(ApiError.EMAIL_ALREADY_EXISTS);
        }
        token.use(now);
        tokens.save(token);
        log.info("E-mail changed: user " + user.getPublicId());
        return new EmailDto(newEmail);
    }

    /* ---------- tokens ---------- */

    private VerificationToken issue(UserEntity user, AccountTokenPurpose purpose, String newEmail, Duration ttl) {
        invalidateOpen(user, purpose);
        VerificationToken token = VerificationToken.generate();
        tokens.save(AccountTokenEntity.issue(user.getId(), purpose, token.hash(), newEmail, now(), ttl));
        return token;
    }

    private void invalidateOpen(UserEntity user, AccountTokenPurpose purpose) {
        LocalDateTime now = now();
        for (AccountTokenEntity open : tokens.findByUserIdAndPurposeAndUsedAtIsNull(user.getId(), purpose)) {
            open.use(now);
            tokens.save(open);
        }
    }

    private AccountTokenEntity usableToken(String rawToken, AccountTokenPurpose purpose) {
        VerificationToken token;
        try {
            token = VerificationToken.of(rawToken);
        } catch (IllegalArgumentException invalid) {
            throw new ApiException(ApiError.INVALID_ACCOUNT_TOKEN);
        }
        return tokens.findByTokenHash(token.hash())
                .filter(found -> found.getPurpose() == purpose && found.isUsable(now()))
                .orElseThrow(() -> new ApiException(ApiError.INVALID_ACCOUNT_TOKEN));
    }

    /*spec 041: short link valid as long as the token; the long link when the shortener is not available*/
    private String link(String base, VerificationToken token, Duration ttl) {
        String longUrl = base + token.value();
        return shortLinks.shorten(longUrl, ttl).orElse(longUrl);
    }

    private static Map<String, Object> values(UserEntity user, VerificationToken token, String link) {
        Map<String, Object> values = new HashMap<>();
        values.put("name", user.getName());
        values.put("link", link);
        values.put("token", token.value());
        return values;
    }

    /*"maria.nova@example.com" -> "m***@example.com"*/
    static String mask(String email) {
        int at = email.indexOf('@');
        if (at < 1) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
