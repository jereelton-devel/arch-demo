package com.huntercodexs.archdemo.authorizator.config.oauth2.service;

import com.huntercodexs.archdemo.authorizator.config.oauth2.model.AuthorizatorEntity;
import com.huntercodexs.archdemo.authorizator.config.oauth2.repository.AuthorizationRepository;
import org.junit.Before;
import org.junit.Test;
import org.springframework.security.oauth2.provider.ClientDetails;
import org.springframework.security.oauth2.provider.NoSuchClientException;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class CustomClientDetailsServiceTest {

    private CustomClientDetailsService service;
    private AuthorizationRepository repository;

    @Before
    public void setUp() {
        repository = mock(AuthorizationRepository.class);
        service = new CustomClientDetailsService();
        service.authorizationRepository = repository;
    }

    @Test
    public void knownClient() {
        when(repository.findByClient("arch_demo_client_1")).thenReturn(new AuthorizatorEntity(
                1L, "arch_demo_client_1", "MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNTU1NTU1NTU1NTU1", "read-write", 3600, 7200));

        ClientDetails details = service.loadClientByClientId("arch_demo_client_1");

        assertEquals("11111111-2222-3333-4444-555555555555", details.getClientSecret());
        assertTrue(details.getScope().contains("write"));
    }

    @Test
    public void partnerClientOnlyUsesClientCredentials() {
        when(repository.findByClient("arch_demo_partner_cine_demo")).thenReturn(new AuthorizatorEntity(
                3L, "arch_demo_partner_cine_demo", "MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNzc3Nzc3Nzc3Nzc3", "partner", 3600, 0));

        ClientDetails details = service.loadClientByClientId("arch_demo_partner_cine_demo");

        assertEquals(Collections.singleton("client_credentials"), details.getAuthorizedGrantTypes());
        assertEquals(Collections.singleton("read"), details.getScope());
    }

    @Test
    public void internalClientOnlyUsesClientCredentialsWithInternalScope() {
        when(repository.findByClient("arch_demo_internal")).thenReturn(new AuthorizatorEntity(
                4L, "arch_demo_internal", "MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtODg4ODg4ODg4ODg4", "internal", 3600, 0));

        ClientDetails details = service.loadClientByClientId("arch_demo_internal");

        assertEquals("11111111-2222-3333-4444-888888888888", details.getClientSecret());
        assertEquals(Collections.singleton("client_credentials"), details.getAuthorizedGrantTypes());
        assertEquals(Collections.singleton("internal"), details.getScope());
    }

    @Test
    public void regularClientsCannotUseClientCredentials() {
        when(repository.findByClient("arch_demo_client_2")).thenReturn(new AuthorizatorEntity(
                2L, "arch_demo_client_2", "MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNjY2NjY2NjY2NjY2", "read", 3600, 7200));

        assertFalse(service.loadClientByClientId("arch_demo_client_2").getAuthorizedGrantTypes()
                .contains("client_credentials"));
    }

    @Test
    public void customerAppUsesPasswordRefreshAndAnonymousClientCredentials() {
        when(repository.findByClient("arch_demo_customer_app")).thenReturn(new AuthorizatorEntity(
                5L, "arch_demo_customer_app", "MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtOTk5OTk5OTk5OTk5", "customer", 3600, 7200));

        ClientDetails details = service.loadClientByClientId("arch_demo_customer_app");

        assertEquals("11111111-2222-3333-4444-999999999999", details.getClientSecret());
        assertEquals(new java.util.HashSet<>(java.util.Arrays.asList("password", "refresh_token", "client_credentials")),
                details.getAuthorizedGrantTypes());
        assertEquals(Collections.singleton("customer"), details.getScope());
    }

    @Test(expected = NoSuchClientException.class)
    public void unknownClient() {
        service.loadClientByClientId("nobody");
    }
}
