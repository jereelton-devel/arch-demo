package com.huntercodexs.cinegate.authorizator.customer.service;

import com.huntercodexs.cinegate.authorizator.config.error.ApiException;
import com.huntercodexs.cinegate.authorizator.customer.dto.CustomerCredentialRequestDto;
import com.huntercodexs.cinegate.authorizator.customer.dto.CustomerCredentialResponseDto;
import com.huntercodexs.cinegate.authorizator.customer.model.CustomerCredentialEntity;
import com.huntercodexs.cinegate.authorizator.customer.model.CustomerStatus;
import com.huntercodexs.cinegate.authorizator.customer.repository.CustomerCredentialRepository;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static com.huntercodexs.cinegate.authorizator.customer.CustomerFixtures.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class CustomerCredentialServiceTest {

    private CustomerCredentialRepository repository;
    private CustomerCredentialService service;
    private CustomerSessionRevoker sessions;

    @Before
    public void setUp() {
        repository = mock(CustomerCredentialRepository.class);
        sessions = mock(CustomerSessionRevoker.class);
        when(repository.saveAndFlush(any(CustomerCredentialEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(repository.save(any(CustomerCredentialEntity.class))).thenAnswer(i -> i.getArgument(0));
        service = new CustomerCredentialService(repository, sessions, CLOCK, 3, 15);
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
                new CustomerCredentialRequestDto("00000000-0000-4000-8000-000000000042", "Maria@Example.com", PASSWORD));

        ArgumentCaptor<CustomerCredentialEntity> saved = ArgumentCaptor.forClass(CustomerCredentialEntity.class);
        verify(repository).save(saved.capture());
        assertTrue(new BCryptPasswordEncoder().matches(PASSWORD, saved.getValue().getPassword()));
        assertEquals("maria@example.com", response.getEmail());
        assertEquals(CustomerStatus.PENDING_VERIFICATION, response.getStatus());
        verify(repository).existsByUserIdOrEmail("00000000-0000-4000-8000-000000000042", "maria@example.com");
    }

    @Test
    public void createRejectsExistingUserOrEmail() {
        when(repository.existsByUserIdOrEmail("00000000-0000-4000-8000-000000000042", "maria@example.com")).thenReturn(true);
        try {
            service.create(new CustomerCredentialRequestDto("00000000-0000-4000-8000-000000000042", "maria@example.com", PASSWORD));
            fail();
        } catch (ApiException e) {
            assertEquals(10001, e.getErrorCode());
        }
        verify(repository, never()).save(any());
    }

    @Test
    public void activateIsIdempotent() {
        CustomerCredentialEntity entity = pending("00000000-0000-4000-8000-000000000042", "maria@example.com");
        when(repository.findByUserId("00000000-0000-4000-8000-000000000042")).thenReturn(Optional.of(entity));

        assertEquals(CustomerStatus.ACTIVE, service.activate("00000000-0000-4000-8000-000000000042").getStatus());
        assertEquals(CustomerStatus.ACTIVE, service.activate("00000000-0000-4000-8000-000000000042").getStatus());

        verify(repository, times(1)).save(entity);
    }

    @Test
    public void activateUnknownCredential() {
        when(repository.findByUserId("00000000-0000-4000-8000-000000000042")).thenReturn(Optional.empty());
        try {
            service.activate("00000000-0000-4000-8000-000000000042");
            fail();
        } catch (ApiException e) {
            assertEquals(10002, e.getErrorCode());
        }
    }

    @Test
    public void deleteIgnoresMissingCredential() {
        when(repository.findByUserId("00000000-0000-4000-8000-000000000042")).thenReturn(Optional.empty());
        service.delete("00000000-0000-4000-8000-000000000042");
        verify(repository, never()).delete(any());

        CustomerCredentialEntity entity = pending("00000000-0000-4000-8000-000000000043", "joao@example.com");
        when(repository.findByUserId("00000000-0000-4000-8000-000000000043")).thenReturn(Optional.of(entity));
        service.delete("00000000-0000-4000-8000-000000000043");
        verify(repository).delete(entity);
    }

    @Test
    public void authenticateActiveCustomer() {
        CustomerCredentialEntity entity = active("00000000-0000-4000-8000-000000000042", "maria@example.com");
        entity.registerFailure(now(), 3, 15);
        when(repository.findByEmail("maria@example.com")).thenReturn(Optional.of(entity));

        UserDetails user = service.authenticate(" MARIA@example.com", PASSWORD);

        assertEquals("customer:00000000-0000-4000-8000-000000000042", user.getUsername());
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
        when(repository.findByEmail("maria@example.com")).thenReturn(Optional.of(pending("00000000-0000-4000-8000-000000000042", "maria@example.com")));
        assertEquals("account not verified", message(() -> service.authenticate("maria@example.com", PASSWORD)));
    }

    @Test
    public void wrongPasswordsLockTheLoginEvenWithTheRightPassword() {
        CustomerCredentialEntity entity = active("00000000-0000-4000-8000-000000000042", "maria@example.com");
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
        when(repository.findByUserId("00000000-0000-4000-8000-000000000042")).thenReturn(Optional.of(active("00000000-0000-4000-8000-000000000042", "maria@example.com")));

        UserDetails user = service.loadByPrincipal("customer:00000000-0000-4000-8000-000000000042");

        assertEquals("customer:00000000-0000-4000-8000-000000000042", user.getUsername());
        assertTrue(user.isEnabled());
        assertTrue(user.isAccountNonLocked());
    }

    @Test
    public void lockedCustomerIsReportedAsLockedOnRefresh() {
        CustomerCredentialEntity entity = active("00000000-0000-4000-8000-000000000042", "maria@example.com");
        entity.registerFailure(now(), 1, 15);
        when(repository.findByUserId("00000000-0000-4000-8000-000000000042")).thenReturn(Optional.of(entity));

        assertFalse(service.loadByPrincipal("customer:00000000-0000-4000-8000-000000000042").isAccountNonLocked());
    }

    @Test(expected = UsernameNotFoundException.class)
    public void removedCustomerOnRefresh() {
        when(repository.findByUserId("00000000-0000-4000-8000-000000000042")).thenReturn(Optional.empty());
        service.loadByPrincipal("customer:00000000-0000-4000-8000-000000000042");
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

    /* ---------- spec 017: password and e-mail ---------- */

    private static final String USER = "00000000-0000-4000-8000-000000000042";

    private static int errorCode(Runnable call) {
        try {
            call.run();
        } catch (ApiException e) {
            return e.getErrorCode();
        }
        throw new AssertionError("ApiException expected");
    }

    @Test
    public void changePasswordStoresTheHashEndsTheLockAndRevokesTheSessions() {
        CustomerCredentialEntity entity = active(USER, "maria@example.com");
        entity.registerFailure(now(), 1, 15);
        when(repository.findByUserId(USER)).thenReturn(Optional.of(entity));

        service.changePassword(USER, "newSecret456");

        assertTrue(new BCryptPasswordEncoder().matches("newSecret456", entity.getPassword()));
        assertFalse(entity.isLocked(now()));
        assertEquals(0, entity.getFailedAttempts());
        verify(sessions).revokeAll("customer:" + USER);
        assertEquals("maria@example.com", entity.getEmail());
    }

    @Test
    public void changePasswordOfUnknownUser() {
        assertEquals(10002, errorCode(() -> service.changePassword(USER, "newSecret456")));
        verifyZeroInteractions(sessions);
    }

    @Test
    public void checkPasswordOkClearsTheFailures() {
        CustomerCredentialEntity entity = active(USER, "maria@example.com");
        entity.registerFailure(now(), 3, 15);
        when(repository.findByUserId(USER)).thenReturn(Optional.of(entity));

        service.checkPassword(USER, PASSWORD);

        assertEquals(0, entity.getFailedAttempts());
        verifyZeroInteractions(sessions);
    }

    @Test
    public void wrongPasswordCountsTowardsTheLock() {
        CustomerCredentialEntity entity = active(USER, "maria@example.com");
        when(repository.findByUserId(USER)).thenReturn(Optional.of(entity));

        assertEquals(10003, errorCode(() -> service.checkPassword(USER, "wrong")));
        assertEquals(10003, errorCode(() -> service.checkPassword(USER, "wrong")));
        assertEquals(10004, errorCode(() -> service.checkPassword(USER, "wrong")));
        assertTrue(entity.isLocked(now()));
        assertEquals(10004, errorCode(() -> service.checkPassword(USER, PASSWORD)));
    }

    @Test
    public void changeEmailKeepsTheOwnerAndTheSessions() {
        CustomerCredentialEntity entity = active(USER, "maria@example.com");
        when(repository.findByUserId(USER)).thenReturn(Optional.of(entity));

        CustomerCredentialResponseDto response = service.changeEmail(USER, " Maria.Nova@Example.com ");

        assertEquals("maria.nova@example.com", response.getEmail());
        assertEquals(USER, response.getUserId());
        assertEquals("customer:" + USER, entity.principal());
        assertTrue(new BCryptPasswordEncoder().matches(PASSWORD, entity.getPassword()));
        verifyZeroInteractions(sessions);
    }

    @Test
    public void changeEmailToTheSameIsIdempotent() {
        when(repository.findByUserId(USER)).thenReturn(Optional.of(active(USER, "maria@example.com")));
        assertEquals("maria@example.com", service.changeEmail(USER, "MARIA@example.com").getEmail());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    public void changeEmailToAnEmailOfAnotherCredential() {
        when(repository.findByUserId(USER)).thenReturn(Optional.of(active(USER, "maria@example.com")));
        when(repository.findByEmail("joao@example.com"))
                .thenReturn(Optional.of(active("00000000-0000-4000-8000-000000000043", "joao@example.com")));
        assertEquals(10001, errorCode(() -> service.changeEmail(USER, "joao@example.com")));
    }

    @Test
    public void changeEmailRaceOnTheUniqueKey() {
        when(repository.findByUserId(USER)).thenReturn(Optional.of(active(USER, "maria@example.com")));
        when(repository.saveAndFlush(any(CustomerCredentialEntity.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("uk_customer_credentials_email"));
        assertEquals(10001, errorCode(() -> service.changeEmail(USER, "joao@example.com")));
    }
}
