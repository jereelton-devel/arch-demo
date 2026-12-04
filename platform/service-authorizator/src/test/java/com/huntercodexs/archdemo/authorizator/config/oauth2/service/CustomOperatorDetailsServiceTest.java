package com.huntercodexs.archdemo.authorizator.config.oauth2.service;

import com.huntercodexs.archdemo.authorizator.config.oauth2.model.OperatorEntity;
import com.huntercodexs.archdemo.authorizator.config.oauth2.repository.OperatorRepository;
import org.junit.Before;
import org.junit.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import static org.junit.Assert.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class CustomOperatorDetailsServiceTest {

    private CustomOperatorDetailsService service;
    private OperatorRepository repository;

    @Before
    public void setUp() {
        repository = mock(OperatorRepository.class);
        service = new CustomOperatorDetailsService();
        service.operatorRepository = repository;
    }

    @Test
    public void activeOperatorIsEnabledAndNotLocked() {
        when(repository.findByUsername("OAUTH2DEMO_USER"))
                .thenReturn(new OperatorEntity(2L, "OAUTH2DEMO_USER", "x", "ROLE_USER", null, 0, 1));

        UserDetails user = service.loadUserByUsername("OAUTH2DEMO_USER");

        assertEquals("OAUTH2DEMO_USER", user.getUsername());
        assertTrue(user.isEnabled());
        assertTrue(user.isAccountNonLocked());
        assertTrue(user.isAccountNonExpired());
        assertTrue(user.isCredentialsNonExpired());
        assertEquals("ROLE_USER", user.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    public void eachCallReturnsItsOwnOperator() {
        when(repository.findByUsername("A")).thenReturn(new OperatorEntity(1L, "A", "x", "ROLE_ADMIN", null, 0, 1));
        when(repository.findByUsername("B")).thenReturn(new OperatorEntity(2L, "B", "x", "ROLE_USER", null, 0, 1));

        UserDetails a = service.loadUserByUsername("A");
        UserDetails b = service.loadUserByUsername("B");

        assertEquals("ROLE_ADMIN", a.getAuthorities().iterator().next().getAuthority());
        assertEquals("ROLE_USER", b.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    public void inactiveOrDeletedOperatorIsDisabled() {
        when(repository.findByUsername("I")).thenReturn(new OperatorEntity(1L, "I", "x", "ROLE_USER", null, 0, 0));
        when(repository.findByUsername("D")).thenReturn(new OperatorEntity(2L, "D", "x", "ROLE_USER", null, 1, 1));

        assertFalse(service.loadUserByUsername("I").isEnabled());
        assertFalse(service.loadUserByUsername("D").isEnabled());
    }

    @Test
    public void customerPrincipalIsLoadedFromTheCustomerCredentials() {
        com.huntercodexs.archdemo.authorizator.customer.service.CustomerCredentialService customers =
                mock(com.huntercodexs.archdemo.authorizator.customer.service.CustomerCredentialService.class);
        UserDetails customer = mock(UserDetails.class);
        when(customers.loadByPrincipal("customer:42")).thenReturn(customer);
        service.customerCredentialService = customers;

        assertSame(customer, service.loadUserByUsername("customer:42"));
        org.mockito.Mockito.verifyZeroInteractions(repository);
    }

    @Test(expected = UsernameNotFoundException.class)
    public void unknownOperator() {
        service.loadUserByUsername("nobody");
    }
}
