package com.huntercodexs.cinegate.authorizator.config.oauth2.service;

import com.huntercodexs.cinegate.authorizator.config.oauth2.model.AuthorizatorEntity;
import com.huntercodexs.cinegate.authorizator.config.oauth2.repository.AuthorizationRepository;
import com.huntercodexs.cinegate.authorizator.customer.service.CustomerClientResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.provider.ClientDetails;
import org.springframework.security.oauth2.provider.ClientDetailsService;
import org.springframework.security.oauth2.provider.ClientRegistrationException;
import org.springframework.security.oauth2.provider.NoSuchClientException;
import org.springframework.security.oauth2.provider.client.BaseClientDetails;
import org.springframework.stereotype.Service;

import java.util.*;

import static com.huntercodexs.cinegate.authorizator.config.oauth2.service.RoleOperator.ROLE_CLIENT;

@Service
public class CustomClientDetailsService implements ClientDetailsService {

    private final Logger LOGGER = LoggerFactory.getLogger(CustomClientDetailsService.class);

	@Autowired
    AuthorizationRepository authorizationRepository;

    static final String PARTNER_SCOPE = "partner";

    /*Platform services calling each other without an end user (jobs, callbacks) - spec 003*/
    static final String INTERNAL_SCOPE = "internal";

    /*Customer app (spec 015): anonymous token (client_credentials) and end customer login (password + refresh)*/
    static final String CUSTOMER_SCOPE = CustomerClientResolver.CUSTOMER_SCOPE;

    @Override
	public ClientDetails loadClientByClientId(String clientId) throws ClientRegistrationException {

        BaseClientDetails details = new BaseClientDetails();

        AuthorizatorEntity authorizatorEntity = authorizationRepository.findByClient(clientId);
        if (authorizatorEntity == null) {
            throw new NoSuchClientException("No client with requested id: " + clientId);
        }
        String secret = new String(Base64.getDecoder().decode(authorizatorEntity.getSecret()));

        details.setClientId(clientId);
        details.setClientSecret(secret);
        details.setAuthorizedGrantTypes(Arrays.asList("password", "authorization_code", "refresh_token"));

        details.setScope(Collections.singletonList("read"));
        if (authorizatorEntity.getScope().equals("read-write")) {
            details.setScope(Arrays.asList("read", "write")); //trust
        }

        /*Partner systems: machine-to-machine only, no operator involved*/
        if (authorizatorEntity.getScope().equals(PARTNER_SCOPE)) {
            details.setAuthorizedGrantTypes(Collections.singletonList("client_credentials"));
            details.setScope(Collections.singletonList("read"));
        }

        /*Internal service account (spec 003): machine-to-machine only, scope "internal"*/
        if (authorizatorEntity.getScope().equals(INTERNAL_SCOPE)) {
            details.setAuthorizedGrantTypes(Collections.singletonList("client_credentials"));
            details.setScope(Collections.singletonList(INTERNAL_SCOPE));
        }

        if (authorizatorEntity.getScope().equals(CUSTOMER_SCOPE)) {
            details.setAuthorizedGrantTypes(Arrays.asList("password", "refresh_token", "client_credentials"));
            details.setScope(Collections.singletonList(CUSTOMER_SCOPE));
        }

        details.setResourceIds(Collections.singletonList("oauth2-resource"));
        details.setAccessTokenValiditySeconds(authorizatorEntity.getAccessTokenValiditySeconds());
        details.setRefreshTokenValiditySeconds(authorizatorEntity.getRefreshTokenValiditySeconds());

        Set<GrantedAuthority> authorities = new HashSet<>();
        authorities.add(new SimpleGrantedAuthority(ROLE_CLIENT.name()));

        details.setAuthorities(authorities);

        return details;
	}
	
}
