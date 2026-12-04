package com.huntercodexs.archdemo.authorizator.customer.service;

import com.huntercodexs.archdemo.authorizator.config.error.ApiException;
import com.huntercodexs.archdemo.authorizator.customer.dto.CustomerCredentialRequestDto;
import com.huntercodexs.archdemo.authorizator.customer.dto.CustomerCredentialResponseDto;
import com.huntercodexs.archdemo.authorizator.customer.model.CustomerCredentialEntity;
import com.huntercodexs.archdemo.authorizator.customer.model.CustomerStatus;
import com.huntercodexs.archdemo.authorizator.customer.repository.CustomerCredentialRepository;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static com.huntercodexs.archdemo.authorizator.customer.CustomerFixtures.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class CustomerCredentialServiceTest {

    private CustomerCredentialRepository repository;
    private CustomerCredentialService service;

    @Before
    public void setUp() {
        repository = mock(CustomerCredentialRepository.class);
        when(repository.save(any(CustomerCredentialEntity.class))).thenAnswer(i -> i.getArgument(0));
        service = new CustomerCredentialService(repository, CLOCK, 3, 15);
    }

    private static String message(Runnable call) {
        try {
            call.run();
        } catch (BadCredentialsException e) {
            return e.getMessage();
        }
        throw new AssertionError("BadCredentialsException expected");
    }

    @Test
    public void createStoresBcryptHashAsPending() {
        CustomerCredentialResponseDto response = service.create(
                new CustomerCredentialRequestDto(42L, "Maria@Example.com", PASSWORD));

        ArgumentCaptor<CustomerCredentialEntity> saved = ArgumentCaptor.forClass(CustomerCredentialEntity.class);
        verify(repository).save(saved.capture());
        assertTrue(new BCryptPasswordEncoder().matches(PASSWORD, saved.getValue().getPassword()));
        assertEquals("maria@example.com", response.getEmail());
        assertEquals(CustomerStatus.PENDING_VERIFICATION, response.getStatus());
        verify(repository).existsByUserIdOrEmail(42L, "maria@example.com");
    }

    @Test
    public void createRejectsExistingUserOrEmail() {
        when(repository.existsByUserIdOrEmail(42L, "maria@example.com")).thenReturn(true);
        try {
            service.create(new CustomerCredentialRequestDto(42L, "maria@example.com", PASSWORD));
            fail();
        } catch (ApiException e) {
            assertEquals(10001, e.getErrorCode());
        }
        verify(repository, never()).save(any());
    }

    @Test
    public void activateIsIdempotent() {
        CustomerCredentialEntity entity = pending(42L, "maria@example.com");
        when(repository.findByUserId(42L)).thenReturn(Optional.of(entity));

        assertEquals(CustomerStatus.ACTIVE, service.activate(42L).getStatus());
        assertEquals(CustomerStatus.ACTIVE, service.activate(42L).getStatus());

        verify(repository, times(1)).save(entity);
    }

    @Test
    public void activateUnknownCredential() {
        when(repository.findByUserId(42L)).thenReturn(Optional.empty());
        try {
            service.activate(42L);
            fail();
        } catch (ApiException e) {
            assertEquals(10002, e.getErrorCode());
        }
    }

    @Test
    public void deleteIgnoresMissingCredential() {
        when(repository.findByUserId(42L)).thenReturn(Optional.empty());
        service.delete(42L);
        verify(repository, never()).delete(any());

        CustomerCredentialEntity entity = pending(43L, "joao@example.com");
        when(repository.findByUserId(43L)).thenReturn(Optional.of(entity));
        service.delete(43L);
        verify(repository).delete(entity);
    }

    @Test
    public void authenticateActiveCustomer() {
        CustomerCredentialEntity entity = active(42L, "maria@example.com");
        entity.registerFailure(now(), 3, 15);
        when(repository.findByEmail("maria@example.com")).thenReturn(Optional.of(entity));

        UserDetails user = service.authenticate(" MARIA@example.com", PASSWORD);

        assertEquals("customer:42", user.getUsername());
        assertEquals("ROLE_CUSTOMER", user.getAuthorities().iterator().next().getAuthority());
        assertEquals(0, entity.getFailedAttempts());
    }

    @Test
    public void unknownEmail() {
        when(repository.findByEmail("x@example.com")).thenReturn(Optional.empty());
        assertEquals("Not Found Customer", message(() -> service.authenticate("x@example.com", PASSWORD)));
    }

    @Test
    public void pendingCustomerCannotLogIn() {
        when(repository.findByEmail("maria@example.com")).thenReturn(Optional.of(pending(42L, "maria@example.com")));
        assertEquals("account not verified", message(() -> service.authenticate("maria@example.com", PASSWORD)));
    }

    @Test
    public void wrongPasswordsLockTheLoginEvenWithTheRightPassword() {
        CustomerCredentialEntity entity = active(42L, "maria@example.com");
        when(repository.findByEmail("maria@example.com")).thenReturn(Optional.of(entity));

        for (int i = 0; i < 3; i++) {
            assertEquals("Invalid Credentials", message(() -> service.authenticate("maria@example.com", "wrong1234")));
        }

        assertTrue(entity.isLocked(now()));
        assertEquals("account locked, try again later",
                message(() -> service.authenticate("maria@example.com", PASSWORD)));
    }

    @Test
    public void loadByPrincipalForRefresh() {
        when(repository.findByUserId(42L)).thenReturn(Optional.of(active(42L, "maria@example.com")));

        UserDetails user = service.loadByPrincipal("customer:42");

        assertEquals("customer:42", user.getUsername());
        assertTrue(user.isEnabled());
        assertTrue(user.isAccountNonLocked());
    }

    @Test
    public void lockedCustomerIsReportedAsLockedOnRefresh() {
        CustomerCredentialEntity entity = active(42L, "maria@example.com");
        entity.registerFailure(now(), 1, 15);
        when(repository.findByUserId(42L)).thenReturn(Optional.of(entity));

        assertFalse(service.loadByPrincipal("customer:42").isAccountNonLocked());
    }

    @Test(expected = UsernameNotFoundException.class)
    public void removedCustomerOnRefresh() {
        when(repository.findByUserId(42L)).thenReturn(Optional.empty());
        service.loadByPrincipal("customer:42");
    }

    @Test(expected = UsernameNotFoundException.class)
    public void malformedPrincipal() {
        service.loadByPrincipal("customer:abc");
    }

    @Test
    public void customerPrincipal() {
        assertTrue(CustomerCredentialService.isCustomerPrincipal("customer:1"));
        assertFalse(CustomerCredentialService.isCustomerPrincipal("OAUTH2DEMO_USER"));
        assertFalse(CustomerCredentialService.isCustomerPrincipal(null));
    }
}
