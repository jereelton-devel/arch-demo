package com.huntercodexs.archdemo.users.service;

import com.huntercodexs.archdemo.users.account.client.CredentialClient;
import com.huntercodexs.archdemo.users.config.error.ApiException;
import com.huntercodexs.archdemo.users.database.model.UserEntity;
import com.huntercodexs.archdemo.users.database.repository.UserRepository;
import com.huntercodexs.archdemo.users.dto.UserRequestDto;
import com.huntercodexs.archdemo.users.domain.AccountStatus;
import com.huntercodexs.archdemo.users.dto.UserResponseDto;
import org.junit.Before;
import org.junit.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class UserServiceTest {

    private UserService service;
    private UserRepository repository;
    private CredentialClient credentialClient;

    @Before
    public void setUp() {
        repository = mock(UserRepository.class);
        when(repository.saveAndFlush(any(UserEntity.class))).thenAnswer(invocation -> {
            UserEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(10L);
            }
            return entity;
        });
        service = new UserService();
        service.userRepository = repository;
        service.credentialClient = credentialClient = mock(CredentialClient.class);
    }

    private static UserRequestDto request(String email) {
        UserRequestDto request = new UserRequestDto();
        request.setName(" Maria da Silva ");
        request.setEmail(email);
        request.setPhone("12999998888");
        request.setBirthDate(LocalDate.of(1990, 5, 20));
        return request;
    }

    private static UserEntity user(Long id, String email) {
        UserEntity entity = new UserEntity();
        entity.setId(id);
        entity.setEmail(email);
        entity.setName("x");
        return entity;
    }

    @Test
    public void createNormalizesAndTimestamps() {
        when(repository.findByEmail("maria@example.com")).thenReturn(Optional.empty());

        UserResponseDto response = service.create(request(" Maria@Example.com "));

        assertEquals(Long.valueOf(10L), response.getId());
        assertEquals("Maria da Silva", response.getName());
        assertEquals("maria@example.com", response.getEmail());
        assertNotNull(response.getCreatedAt());
        assertEquals(response.getCreatedAt(), response.getUpdatedAt());
        /*spec 015: users created by the operator CRUD are active (no email verification)*/
        assertEquals(AccountStatus.ACTIVE, response.getStatus());
    }

    @Test
    public void createRejectsDuplicatedEmail() {
        when(repository.findByEmail("maria@example.com")).thenReturn(Optional.of(user(1L, "maria@example.com")));
        try {
            service.create(request("maria@example.com"));
            fail();
        } catch (ApiException e) {
            assertEquals(2002, e.getErrorCode());
        }
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    public void updateKeepingOwnEmail() {
        when(repository.findById(1L)).thenReturn(Optional.of(user(1L, "maria@example.com")));
        when(repository.findByEmail("maria@example.com")).thenReturn(Optional.of(user(1L, "maria@example.com")));

        UserResponseDto response = service.update(1L, request("maria@example.com"));

        assertEquals("Maria da Silva", response.getName());
    }

    @Test
    public void updateToEmailOfAnotherUser() {
        when(repository.findById(1L)).thenReturn(Optional.of(user(1L, "maria@example.com")));
        when(repository.findByEmail("joao@example.com")).thenReturn(Optional.of(user(2L, "joao@example.com")));
        try {
            service.update(1L, request("joao@example.com"));
            fail();
        } catch (ApiException e) {
            assertEquals(2002, e.getErrorCode());
        }
    }

    @Test
    public void unknownUser() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        try {
            service.get(99L);
            fail();
        } catch (ApiException e) {
            assertEquals(2001, e.getErrorCode());
        }
    }

    @Test
    public void deleteRemovesTheCredentialOnlyOfSelfSignedUpCustomers() {
        UserEntity operatorUser = user(1L, "operator@example.com");
        when(repository.findById(1L)).thenReturn(Optional.of(operatorUser));
        service.delete(1L);
        verify(repository).delete(operatorUser);
        verifyZeroInteractions(credentialClient);

        UserEntity customer = com.huntercodexs.archdemo.users.database.model.UserEntity.pendingCustomer(
                com.huntercodexs.archdemo.users.domain.Cpf.of("52998224725"), "1.0", java.time.LocalDateTime.now());
        customer.setId(2L);
        when(repository.findById(2L)).thenReturn(Optional.of(customer));
        service.delete(2L);
        verify(credentialClient).delete(2L);
    }

    /*spec 002, B5: the operator CRUD cannot change the email (login) of a self signed-up customer*/
    @Test
    public void updateCannotChangeTheEmailOfACustomerAccount() {
        UserEntity customer = UserEntity.pendingCustomer(
                com.huntercodexs.archdemo.users.domain.Cpf.of("52998224725"), "1.0", java.time.LocalDateTime.now());
        customer.setId(2L);
        customer.setEmail("maria@example.com");
        customer.setName("Maria");
        when(repository.findById(2L)).thenReturn(Optional.of(customer));
        try {
            service.update(2L, request("other@example.com"));
            fail();
        } catch (ApiException e) {
            assertEquals(2010, e.getErrorCode());
        }
        verify(repository, never()).saveAndFlush(any(UserEntity.class));

        when(repository.findByEmail("maria@example.com")).thenReturn(Optional.of(customer));
        UserResponseDto updated = service.update(2L, request(" Maria@Example.com "));
        assertEquals("maria@example.com", updated.getEmail());
        assertEquals("Maria da Silva", updated.getName());
    }
}
