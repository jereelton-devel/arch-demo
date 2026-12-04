package com.huntercodexs.archdemo.authorizator.customer.service;

import com.huntercodexs.archdemo.authorizator.config.oauth2.model.AuthorizatorEntity;
import com.huntercodexs.archdemo.authorizator.config.oauth2.repository.AuthorizationRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Tells whether the token request was made by a customer app client (scope "customer"). In the token endpoint the
 * security context holds the authenticated client (basic auth or form client credentials), so the password grant
 * knows which credentials table to use.
 */
@Component
public class CustomerClientResolver {

    public static final String CUSTOMER_SCOPE = "customer";

    private final AuthorizationRepository authorizationRepository;

    public CustomerClientResolver(AuthorizationRepository authorizationRepository) {
        this.authorizationRepository = authorizationRepository;
    }

    public boolean isCustomerClientRequest() {
        Authentication client = SecurityContextHolder.getContext().getAuthentication();
        if (client == null || client.getName() == null) {
            return false;
        }
        AuthorizatorEntity entity = authorizationRepository.findByClient(client.getName());
        return entity != null && CUSTOMER_SCOPE.equals(entity.getScope());
    }
}
