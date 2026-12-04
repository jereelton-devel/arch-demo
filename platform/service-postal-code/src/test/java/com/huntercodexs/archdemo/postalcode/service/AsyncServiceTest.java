package com.huntercodexs.archdemo.postalcode.service;

import com.huntercodexs.archdemo.postalcode.config.codexsresponser.exception.CodexsResponserException;
import com.huntercodexs.archdemo.postalcode.dto.AddressResponseDto;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static com.huntercodexs.archdemo.postalcode.config.codexsresponser.settings.CodexsResponserSettings.codexsResponserExpectedErrors.SERVICE_ERROR_NOT_FOUND;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Spec 002 (R7): the async search runs after the client got 202; its errors stay in the log and the webhook is only
 * called with a found address.
 */
public class AsyncServiceTest {

    private SyncService syncService;
    private AsyncService asyncService;

    @Before
    public void setUp() {
        syncService = mock(SyncService.class);
        asyncService = spy(new AsyncService());
        ReflectionTestUtils.setField(asyncService, "syncService", syncService);
    }

    @Test
    public void foundAddressIsSentToTheWebhook() {
        AddressResponseDto address = new AddressResponseDto();
        address.setCep("12090-002");
        when(syncService.runAddressSync("12090002")).thenReturn(address);
        doNothing().when(asyncService).sendAsyncResponse(any(), anyString());

        asyncService.runAddressAsync("12090002", "http://203.0.113.10/hook");

        verify(asyncService).sendAsyncResponse(address, "http://203.0.113.10/hook");
    }

    @Test
    public void searchErrorIsNotPropagatedNorSent() {
        when(syncService.runAddressSync("99999999")).thenThrow(new CodexsResponserException(SERVICE_ERROR_NOT_FOUND));

        asyncService.runAddressAsync("99999999", "http://203.0.113.10/hook");

        verify(asyncService, never()).sendAsyncResponse(any(), anyString());
    }

    @Test
    public void webhookFailureIsOnlyLogged() {
        /*a URL without host fails before any network access; the exception must not escape*/
        asyncService.sendAsyncResponse(new AddressResponseDto(), "http://");
    }
}
