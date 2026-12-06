package com.huntercodexs.cinegate.authorizator.config.oauth2.service;

import com.huntercodexs.cinegate.authorizator.config.oauth2.repository.OperatorRepository;
import com.huntercodexs.cinegate.authorizator.customer.service.CustomerClientResolver;
import com.huntercodexs.cinegate.authorizator.customer.service.CustomerCredentialService;
import org.junit.Before;
import org.junit.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Password grant of the customer app (spec 015): customer credentials instead of operators.
 */
public class CustomAuthenticationServiceCustomerTest {

    private CustomAuthenticationService service;
    private CustomerClientResolver resolver;
    private CustomerCredentialService customers;
    private OperatorRepository operators;

    @Before
    public void setUp() {
        service = new CustomAuthenticationService();
        resolver = mock(CustomerClientResolver.class);
        customers = mock(CustomerCredentialService.class);
        operators = mock(OperatorRepository.class);
        service.customerClientResolver = resolver;
        service.customerCredentialService = customers;
        service.operatorRepository = operators;
    }

    @Test
    public void customerAppAuthenticatesCustomers() {
        when(resolver.isCustomerClientRequest()).thenReturn(true);
        when(customers.authenticate("maria@example.com", "secret123")).thenReturn(
                new User("customer:00000000-0000-4000-8000-000000000042", "", AuthorityUtils.createAuthorityList("ROLE_CUSTOMER")));

        Authentication auth = service.authenticate(new UsernamePasswordAuthenticationToken("maria@example.com", "secret123"));

        assertEquals("customer:00000000-0000-4000-8000-000000000042", auth.getName());
        assertNull(auth.getCredentials());
        assertEquals("ROLE_CUSTOMER", auth.getAuthorities().iterator().next().getAuthority());
        verifyZeroInteractions(operators);
    }

    @Test
    public void customerFailureMessageGoesToInvalidGrant() {
        when(resolver.isCustomerClientRequest()).thenReturn(true);
        when(customers.authenticate(anyString(), anyString())).thenThrow(new BadCredentialsException("account not verified"));
        try {
            service.authenticate(new UsernamePasswordAuthenticationToken("maria@example.com", "secret123"));
            fail();
        } catch (BadCredentialsException e) {
            assertEquals("Credentials Fail: account not verified", e.getMessage());
        }
    }

    @Test
    public void otherClientsKeepAuthenticatingOperators() {
        when(resolver.isCustomerClientRequest()).thenReturn(false);
        try {
            service.authenticate(new UsernamePasswordAuthenticationToken("maria@example.com", "secret123"));
            fail();
        } catch (BadCredentialsException e) {
            assertEquals("Credentials Fail: Not Found Operator", e.getMessage());
        }
        verify(operators).findByUsername("maria@example.com");
        verifyZeroInteractions(customers);
    }
}
