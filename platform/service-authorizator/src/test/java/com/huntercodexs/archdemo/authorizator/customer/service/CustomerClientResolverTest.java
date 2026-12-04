package com.huntercodexs.archdemo.authorizator.customer.service;

import com.huntercodexs.archdemo.authorizator.config.oauth2.model.AuthorizatorEntity;
import com.huntercodexs.archdemo.authorizator.config.oauth2.repository.AuthorizationRepository;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class CustomerClientResolverTest {

    private CustomerClientResolver resolver;

    @Before
    public void setUp() {
        AuthorizationRepository repository = mock(AuthorizationRepository.class);
        when(repository.findByClient("arch_demo_customer_app"))
                .thenReturn(new AuthorizatorEntity(5L, "arch_demo_customer_app", "x", "customer", 3600, 7200));
        when(repository.findByClient("arch_demo_client_1"))
                .thenReturn(new AuthorizatorEntity(1L, "arch_demo_client_1", "x", "read-write", 3600, 7200));
        resolver = new CustomerClientResolver(repository);
    }

    @After
    public void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private static void authenticatedClient(String client) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(client, null));
    }

    @Test
    public void customerAppClient() {
        authenticatedClient("arch_demo_customer_app");
        assertTrue(resolver.isCustomerClientRequest());
    }

    @Test
    public void operatorClient() {
        authenticatedClient("arch_demo_client_1");
        assertFalse(resolver.isCustomerClientRequest());
    }

    @Test
    public void unknownOrMissingClient() {
        assertFalse(resolver.isCustomerClientRequest());
        authenticatedClient("other");
        assertFalse(resolver.isCustomerClientRequest());
    }
}
