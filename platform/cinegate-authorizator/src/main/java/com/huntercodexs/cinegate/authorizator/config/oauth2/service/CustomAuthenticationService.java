package com.huntercodexs.cinegate.authorizator.config.oauth2.service;

import com.huntercodexs.cinegate.authorizator.config.oauth2.model.OperatorEntity;
import com.huntercodexs.cinegate.authorizator.config.oauth2.repository.OperatorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.huntercodexs.cinegate.authorizator.customer.service.CustomerClientResolver;
import com.huntercodexs.cinegate.authorizator.customer.service.CustomerCredentialService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Pattern;

@Service
public class CustomAuthenticationService implements AuthenticationManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(CustomAuthenticationService.class);

    /*Same pattern used by BCryptPasswordEncoder (Spring Security 5.0 only supports $2a$)*/
    private static final Pattern BCRYPT_PATTERN = Pattern.compile("\\A\\$2a?\\$\\d\\d\\$[./0-9A-Za-z]{53}");

    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();

    @Autowired
    CustomOperatorDetailsService customOperatorDetailsService;

    @Autowired
    OperatorRepository operatorRepository;

    @Autowired
    CustomerClientResolver customerClientResolver;

    @Autowired
    CustomerCredentialService customerCredentialService;

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String username = authentication.getPrincipal() == null ? "" : authentication.getPrincipal().toString();
        String password = authentication.getCredentials() == null ? "" : authentication.getCredentials().toString();
        /*Password grant of the customer app client (scope "customer"): end customers, not operators (spec 015)*/
        if (customerClientResolver != null && customerClientResolver.isCustomerClientRequest()) {
            return authenticateCustomer(username, password);
        }
        return authenticateWithDatabase(username, password);
    }

    private Authentication authenticateCustomer(String email, String password) {
        if (email.equals("") || password.equals("")) {
            throw new BadCredentialsException("Credentials Fail: Missing Credentials");
        }
        try {
            UserDetails customer = customerCredentialService.authenticate(email, password);
            return new UsernamePasswordAuthenticationToken(customer, null, customer.getAuthorities());
        } catch (BadCredentialsException bc) {
            LOGGER.warn("Customer authentication failed: {}", bc.getMessage());
            throw new BadCredentialsException("Credentials Fail: " + bc.getMessage());
        }
    }

    private Authentication authenticateWithDatabase(String usernameCred, String passwordCred) {
        if (usernameCred.equals("") || passwordCred.equals("")) {
            throw new BadCredentialsException("Missing Credentials");
        }

        try {

            OperatorEntity operatorEntity = operatorRepository.findByUsername(usernameCred);

            if (operatorEntity == null || operatorEntity.getUsername().equals("")) {
                throw new BadCredentialsException("Not Found Operator");
            }

            if (operatorEntity.getStatus() == 0) {
                throw new BadCredentialsException("Inactive Operator");
            }

            if (operatorEntity.getDeleted() == 1) {
                throw new BadCredentialsException("Deleted Operator");
            }

            if (!isValidCredentials(passwordCred, operatorEntity.getPassword())) {
                throw new BadCredentialsException("Invalid Credentials");
            }

            UserDetails userDetails = customOperatorDetailsService.loadUserByUsername(usernameCred);
            if (userDetails instanceof CredentialsContainer) {
                /*the authentication is persisted by the token store: never keep passwords in it*/
                ((CredentialsContainer) userDetails).eraseCredentials();
            }
            return new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

        } catch (BadCredentialsException bc) {
            LOGGER.warn("Authentication failed for operator [{}]: {}", usernameCred, bc.getMessage());
            throw new BadCredentialsException("Credentials Fail: " + bc.getMessage());
        }

    }

    /**
     * Passwords should be stored as BCrypt ($2a$) hashes. Plain text values are still accepted for
     * databases created before the hash migration (see database.sql), with a warning in the log.
     */
    static boolean isValidCredentials(String passwordCredentials, String storedPassword) {
        if (storedPassword == null) {
            return false;
        }
        if (BCRYPT_PATTERN.matcher(storedPassword).matches()) {
            return BCRYPT.matches(passwordCredentials, storedPassword);
        }
        LOGGER.warn("Operator password stored without hash (legacy): migrate it to BCrypt");
        return MessageDigest.isEqual(
                passwordCredentials.getBytes(StandardCharsets.UTF_8),
                storedPassword.getBytes(StandardCharsets.UTF_8));
    }

}
