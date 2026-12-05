package com.huntercodexs.cinegate.postalcode.client;

import com.huntercodexs.cinegate.postalcode.config.codexsresponser.exception.CodexsResponserException;
import com.huntercodexs.cinegate.postalcode.dto.AddressResponseDto;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Spec 002 (R7 e B8): ViaCEP call. A failure is answered as 500 / errorCode 10 with a generic message; the
 * exception message (URL, network details) stays in the log.
 */
public class AddressClientTest {

    private static final String URL = "https://viacep.com.br/ws/12090002/json/";

    private RestTemplate restTemplate;
    private AddressClient client;

    @Before
    public void setUp() {
        restTemplate = mock(RestTemplate.class);
        client = new AddressClient();
        ReflectionTestUtils.setField(client, "urlAddressSearch", "https://viacep.com.br/ws/@postal_code/json/");
        ReflectionTestUtils.setField(client, "restTemplate", restTemplate);
    }

    @Test
    public void postalCodeGoesIntoTheViaCepUrl() {
        AddressResponseDto body = new AddressResponseDto();
        body.setCep("12090-002");
        when(restTemplate.exchange(eq(URL), eq(HttpMethod.GET), any(HttpEntity.class), eq(AddressResponseDto.class)))
                .thenReturn(ResponseEntity.ok(body));
        assertSame(body, client.addressSearch("12090002").getBody());
    }

    @Test
    public void networkErrorDoesNotExposeItsMessage() {
        when(restTemplate.exchange(eq(URL), eq(HttpMethod.GET), any(HttpEntity.class), eq(AddressResponseDto.class)))
                .thenThrow(new ResourceAccessException("I/O error on GET request for \"" + URL + "\": Connection refused"));
        assertGenericError();
    }

    @Test
    public void viaCepErrorDoesNotExposeItsMessage() {
        when(restTemplate.exchange(eq(URL), eq(HttpMethod.GET), any(HttpEntity.class), eq(AddressResponseDto.class)))
                .thenThrow(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE, "upstream proxy 10.0.0.9"));
        assertGenericError();
    }

    private void assertGenericError() {
        try {
            client.addressSearch("12090002");
            fail("expected CodexsResponserException");
        } catch (CodexsResponserException e) {
            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, e.getHttpStatus());
            assertEquals(10, e.getErrorCode());
            assertEquals("[EXCEPTION] Occours an error an AddressClient: address search unavailable", e.getMessage());
            assertFalse(e.getMessage().contains("viacep"));
        }
    }
}
