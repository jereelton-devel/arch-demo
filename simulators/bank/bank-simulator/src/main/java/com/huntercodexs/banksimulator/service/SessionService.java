package com.huntercodexs.banksimulator.service;

import com.huntercodexs.banksimulator.config.error.ApiError;
import com.huntercodexs.banksimulator.config.error.ApiException;
import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.SessionEntity;
import com.huntercodexs.banksimulator.database.repository.AccountRepository;
import com.huntercodexs.banksimulator.database.repository.SessionRepository;
import com.huntercodexs.banksimulator.dto.LoginRequestDto;
import com.huntercodexs.banksimulator.dto.SessionDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

/**
 * Login of the bank app and the password checks (spec 042). Not transactional on purpose: a wrong password is saved
 * even when the request then fails (the lock must count it).
 */
@Slf4j
@Service
public class SessionService {

    public static final PasswordEncoder PASSWORDS = new BCryptPasswordEncoder();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String BEARER = "Bearer ";

    @Autowired
    AccountRepository accounts;

    @Autowired
    SessionRepository sessions;

    @Autowired
    Clock clock;

    @Value("${bank.session-minutes:30}")
    long sessionMinutes = 30;

    @Value("${bank.login.max-attempts:3}")
    int maxAttempts = 3;

    @Value("${bank.login.lock-minutes:15}")
    long lockMinutes = 15;

    public SessionDto login(LoginRequestDto request) {
        AccountEntity account = accounts.findByBranchAndNumber(request.getBranch().trim(), request.getAccount().trim())
                .orElseThrow(() -> new ApiException(ApiError.INVALID_LOGIN));
        checkPassword(account, request.getPassword(), ApiError.INVALID_LOGIN);
        String token = newToken();
        SessionEntity session = sessions.save(SessionEntity.open(account, sha256(token), now(), sessionMinutes));
        log.info("Login of account " + account.getBranch() + "/" + account.getNumber());
        return new SessionDto(token, session.getExpiresAt(), account.getHolderName());
    }

    public void logout(String authorization) {
        sessions.findByTokenHash(sha256(tokenOf(authorization))).ifPresent(sessions::delete);
    }

    /** The account of the session in the Authorization header (14003 when missing, unknown or expired). */
    public AccountEntity account(String authorization) {
        Optional<SessionEntity> session = sessions.findByTokenHash(sha256(tokenOf(authorization)));
        if (!session.isPresent() || !session.get().isActive(now())) {
            throw new ApiException(ApiError.INVALID_SESSION);
        }
        return session.get().getAccount();
    }

    /**
     * Checks the password of the account (login and payment confirmation): locked -> 14002; wrong -> counted, then
     * 14002 when it locked the account, otherwise the given error; right -> the count starts again.
     */
    public void checkPassword(AccountEntity account, String password, ApiError wrong) {
        LocalDateTime now = now();
        if (account.isLocked(now)) {
            throw new ApiException(ApiError.ACCOUNT_LOCKED);
        }
        if (password == null || !PASSWORDS.matches(password, account.getPasswordHash())) {
            boolean locked = account.registerFailure(now, maxAttempts, lockMinutes);
            accounts.save(account);
            if (locked) {
                log.info("Account " + account.getBranch() + "/" + account.getNumber() + " locked by wrong passwords");
                throw new ApiException(ApiError.ACCOUNT_LOCKED);
            }
            throw new ApiException(wrong);
        }
        if (account.getFailedAttempts() > 0 || account.getLockedUntil() != null) {
            account.clearFailures();
            accounts.save(account);
        }
    }

    private static String tokenOf(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER) || authorization.length() <= BEARER.length()) {
            throw new ApiException(ApiError.INVALID_SESSION);
        }
        return authorization.substring(BEARER.length()).trim();
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }
}
