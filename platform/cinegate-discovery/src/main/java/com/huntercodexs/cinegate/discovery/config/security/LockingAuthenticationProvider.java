package com.huntercodexs.cinegate.discovery.config.security;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

/**
 * Spec 039 (R5): user name and password check (form and basic) guarded by {@link LoginAttempts}. While locked, the
 * attempt is refused before the password is checked (form: /admin/login?error; basic: 401).
 * The address is the one of the connection: through the ROUTER it is the address of the ROUTER (D4); the
 * X-Forwarded-For of a client is not trusted.
 */
public class LockingAuthenticationProvider extends DaoAuthenticationProvider {

    private final LoginAttempts loginAttempts;

    public LockingAuthenticationProvider(LoginAttempts loginAttempts) {
        this.loginAttempts = loginAttempts;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String username = authentication.getName();
        String address = addressOf(authentication);
        if (loginAttempts.isLocked(username, address)) {
            throw new LockedException("Too many failed attempts, try again later");
        }
        try {
            Authentication result = super.authenticate(authentication);
            loginAttempts.succeeded(username, address);
            return result;
        } catch (BadCredentialsException e) {
            loginAttempts.failed(username, address);
            throw e;
        }
    }

    static String addressOf(Authentication authentication) {
        Object details = authentication.getDetails();
        return details instanceof WebAuthenticationDetails ? ((WebAuthenticationDetails) details).getRemoteAddress() : null;
    }
}
