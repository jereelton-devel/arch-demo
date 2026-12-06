package com.huntercodexs.cinegate.useraddresses.service;

import com.huntercodexs.cinegate.useraddresses.client.CepClient;
import com.huntercodexs.cinegate.useraddresses.client.UsersClient;
import com.huntercodexs.cinegate.useraddresses.config.error.ApiError;
import com.huntercodexs.cinegate.useraddresses.config.error.ApiException;
import com.huntercodexs.cinegate.useraddresses.database.model.UserAddressEntity;
import com.huntercodexs.cinegate.useraddresses.database.repository.UserAddressRepository;
import com.huntercodexs.cinegate.useraddresses.dto.CepResponseDto;
import com.huntercodexs.cinegate.useraddresses.dto.UserAddressRequestDto;
import com.huntercodexs.cinegate.useraddresses.dto.UserAddressResponseDto;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

public class UserAddressServiceTest {

    private UserAddressService service;
    private UserAddressRepository repository;
    private UsersClient usersClient;
    private CepClient cepClient;

    @Before
    public void setUp() {
        repository = mock(UserAddressRepository.class);
        usersClient = mock(UsersClient.class);
        cepClient = mock(CepClient.class);
        when(repository.save(any(UserAddressEntity.class))).thenAnswer(invocation -> {
            UserAddressEntity entity = invocation.getArgument(0);
            entity.setId(5L);
            return entity;
        });
        service = new UserAddressService();
        service.repository = repository;
        service.usersClient = usersClient;
        service.cepClient = cepClient;
    }

    private static UserAddressRequestDto request() {
        UserAddressRequestDto request = new UserAddressRequestDto();
        request.setUserId("00000000-0000-4000-8000-000000000042");
        request.setPostalCode("12090-002");
        request.setNumber(" 100 ");
        request.setComplement("Apto 12");
        return request;
    }

    @Test
    public void createFillsAddressFromPostalCode() {
        CepResponseDto cep = new CepResponseDto();
        cep.setCep("12090-002");
        cep.setLogradouro("Rua São Caetano");
        cep.setBairro("Campos Elíseos");
        cep.setLocalidade("Taubaté");
        cep.setUf("SP");
        when(cepClient.lookup("12090002")).thenReturn(cep);

        UserAddressResponseDto response = service.create(request());

        verify(usersClient).ensureUserExists("00000000-0000-4000-8000-000000000042");
        assertTrue(response.getId().matches(com.huntercodexs.cinegate.useraddresses.domain.PublicId.PATTERN));
        assertEquals("12090002", response.getPostalCode());
        assertEquals("Rua São Caetano", response.getStreet());
        assertEquals("100", response.getNumber());
        assertEquals("Apto 12", response.getComplement());
        assertEquals("Campos Elíseos", response.getNeighborhood());
        assertEquals("Taubaté", response.getCity());
        assertEquals("SP", response.getState());
    }

    @Test
    public void unknownUserStopsBeforePostalCodeLookup() {
        doThrow(new ApiException(ApiError.USER_NOT_FOUND)).when(usersClient).ensureUserExists("00000000-0000-4000-8000-000000000042");
        try {
            service.create(request());
            fail();
        } catch (ApiException e) {
            assertEquals(3002, e.getErrorCode());
        }
        verify(cepClient, never()).lookup(anyString());
        verify(repository, never()).save(any());
    }

    @Test
    public void postalCodeNotFoundIsNotSaved() {
        when(cepClient.lookup("12090002")).thenThrow(new ApiException(ApiError.POSTAL_CODE_NOT_FOUND));
        try {
            service.create(request());
            fail();
        } catch (ApiException e) {
            assertEquals(3003, e.getErrorCode());
        }
        verify(repository, never()).save(any());
    }
}
