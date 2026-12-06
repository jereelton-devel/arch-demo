package com.huntercodexs.cinegate.authorizator.customer.service;

import com.huntercodexs.cinegate.authorizator.config.error.ApiError;
import com.huntercodexs.cinegate.authorizator.config.error.ApiException;
import com.huntercodexs.cinegate.authorizator.customer.dto.CustomerCredentialRequestDto;
import com.huntercodexs.cinegate.authorizator.customer.dto.CustomerCredentialResponseDto;
import com.huntercodexs.cinegate.authorizator.customer.model.CustomerCredentialEntity;
import com.huntercodexs.cinegate.authorizator.customer.model.PublicId;
import com.huntercodexs.cinegate.authorizator.customer.repository.CustomerCredentialRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Customer credentials (spec 015): creation and activation for CINEGATE-USERS (internal routes), login of the
 * password grant of the customer app client and reload of the customer on refresh_token.
 */
@Slf4j
@Service
public class CustomerCredentialService {

    public static final String ROLE_CUSTOMER = "ROLE_CUSTOMER";

    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();

    private final CustomerCredentialRepository repository;
    private final Clock clock;
    private final int maxFailedAttempts;
    private final int lockMinutes;

    public CustomerCredentialService(
            CustomerCredentialRepository repository,
            Clock clock,
            @Value("${auth.customer.max-failed-attempts:5}") int maxFailedAttempts,
            @Value("${auth.customer.lock-minutes:15}") int lockMinutes) {
        this.repository = repository;
        this.clock = clock;
        this.maxFailedAttempts = maxFailedAttempts;
        this.lockMinutes = lockMinutes;
    }

    public CustomerCredentialResponseDto create(CustomerCredentialRequestDto request) {
        String email = CustomerCredentialEntity.normalizeEmail(request.getEmail());
        if (repository.existsByUserIdOrEmail(request.getUserId(), email)) {
            throw new ApiException(ApiError.CREDENTIAL_ALREADY_EXISTS);
        }
        CustomerCredentialEntity entity = CustomerCredentialEntity.pending(
                request.getUserId(), email, BCRYPT.encode(request.getPassword()), now());
        log.info("Customer credential created for user {}", request.getUserId());
        return CustomerCredentialResponseDto.of(repository.save(entity));
    }

    public CustomerCredentialResponseDto activate(String userId) {
        CustomerCredentialEntity entity = repository.findByUserId(userId)
                .orElseThrow(() -> new ApiException(ApiError.CREDENTIAL_NOT_FOUND));
        if (!entity.isActive()) {
            entity.activate(now());
            entity = repository.save(entity);
            log.info("Customer credential activated for user {}", userId);
        }
        return CustomerCredentialResponseDto.of(entity);
    }

    /*Sign-up compensation and user removal: deleting a missing credential is not an error*/
    public void delete(String userId) {
        repository.findByUserId(userId).ifPresent(entity -> {
            repository.delete(entity);
            log.info("Customer credential removed for user {}", userId);
        });
    }

    /**
     * Password grant of the customer app. Wrong passwords count towards the temporary lock; the messages end up
     * in the OAuth2 invalid_grant error.
     */
    public UserDetails authenticate(String email, String password) {
        LocalDateTime now = now();
        CustomerCredentialEntity entity = repository.findByEmail(CustomerCredentialEntity.normalizeEmail(email))
                .orElseThrow(() -> new BadCredentialsException("Not Found Customer"));

        if (entity.isLocked(now)) {
            throw new BadCredentialsException("account locked, try again later");
        }
        if (!BCRYPT.matches(password, entity.getPassword())) {
            entity.registerFailure(now, maxFailedAttempts, lockMinutes);
            repository.save(entity);
            throw new BadCredentialsException("Invalid Credentials");
        }
        if (!entity.isActive()) {
            throw new BadCredentialsException("account not verified");
        }
        entity.registerSuccess(now);
        repository.save(entity);
        return userDetails(entity, now);
    }

    public static boolean isCustomerPrincipal(String username) {
        return username != null && username.startsWith(CustomerCredentialEntity.PRINCIPAL_PREFIX);
    }

    /*refresh_token: the customer is reloaded by the principal "customer:{userId}"*/
    public UserDetails loadByPrincipal(String principal) {
        String userId = parseUserId(principal);
        CustomerCredentialEntity entity = (userId == null ? null : repository.findByUserId(userId).orElse(null));
        if (entity == null) {
            throw new UsernameNotFoundException("Not Found Customer");
        }
        return userDetails(entity, now());
    }

    private static String parseUserId(String principal) {
        if (!isCustomerPrincipal(principal)) {
            return null;
        }
        String userId = principal.substring(CustomerCredentialEntity.PRINCIPAL_PREFIX.length());
        return PublicId.isValid(userId) ? userId : null;
    }

    private static UserDetails userDetails(CustomerCredentialEntity entity, LocalDateTime now) {
        return new User(
                entity.principal(),
                "",
                entity.isActive(),
                true,
                true,
                !entity.isLocked(now),
                AuthorityUtils.createAuthorityList(ROLE_CUSTOMER));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
