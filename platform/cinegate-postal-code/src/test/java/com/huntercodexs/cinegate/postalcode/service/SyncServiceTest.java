package com.huntercodexs.cinegate.postalcode.service;

import com.huntercodexs.cinegate.postalcode.client.AddressClient;
import com.huntercodexs.cinegate.postalcode.config.codexsresponser.exception.CodexsResponserException;
import com.huntercodexs.cinegate.postalcode.database.model.AddressEntity;
import com.huntercodexs.cinegate.postalcode.database.repository.AddressRepository;
import com.huntercodexs.cinegate.postalcode.dto.AddressResponseDto;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.ResponseEntity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

public class SyncServiceTest {

    private SyncService service;
    private AddressRepository repository;
    private AddressClient client;

    @Before
    public void setUp() {
        repository = mock(AddressRepository.class);
        client = mock(AddressClient.class);
        service = new SyncService();
        service.addressRepository = repository;
        service.addressClient = client;
    }

    @Test
    public void normalizePostalCode() {
        assertEquals("12090002", SyncService.normalizePostalCode("12090-002"));
        assertEquals("12090002", SyncService.normalizePostalCode(" 12090002 "));
    }

    @Test
    public void cacheLookupUsesNormalizedPostalCode() {
        AddressEntity cached = new AddressEntity();
        cached.setCep("12090002");
        cached.setLocalidade("Taubaté");
        when(repository.findByCep("12090002")).thenReturn(cached);

        AddressResponseDto response = service.runAddressSync("12090-002");

        assertEquals("Taubaté", response.getLocalidade());
        verify(client, never()).addressSearch(anyString());
    }

    @Test
    public void addressFromClientIsSavedWithoutHyphen() {
        AddressResponseDto found = new AddressResponseDto();
        found.setCep("12090-002");
        when(client.addressSearch("12090002")).thenReturn(ResponseEntity.ok(found));

        service.runAddressSync("12090002");

        ArgumentCaptor<AddressEntity> saved = ArgumentCaptor.forClass(AddressEntity.class);
        verify(repository).save(saved.capture());
        assertEquals("12090002", saved.getValue().getCep());
    }

    @Test
    public void notFoundWhenClientReturnsNoBodyOrNoCep() {
        when(client.addressSearch("99999999")).thenReturn(ResponseEntity.ok().<AddressResponseDto>build());
        try {
            service.runAddressSync("99999999");
            fail();
        } catch (CodexsResponserException e) {
            assertEquals(120, e.getErrorCode());
        }

        when(client.addressSearch("88888888")).thenReturn(ResponseEntity.ok(new AddressResponseDto()));
        try {
            service.runAddressSync("88888888");
            fail();
        } catch (CodexsResponserException e) {
            assertEquals(120, e.getErrorCode());
        }
    }
}
