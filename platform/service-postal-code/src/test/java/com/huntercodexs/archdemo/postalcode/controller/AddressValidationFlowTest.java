package com.huntercodexs.archdemo.postalcode.controller;

import com.huntercodexs.archdemo.postalcode.config.codexsresponser.handler.CodexsResponserRequestHandler;
import com.huntercodexs.archdemo.postalcode.dto.AddressRequestDto;
import com.huntercodexs.archdemo.postalcode.dto.AddressResponseDto;
import com.huntercodexs.archdemo.postalcode.service.AddressService;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spec 002, B6: the postal code goes into the ViaCEP URL, so only 8 digits (optional "-") are accepted; the legacy
 * validation answer names the field.
 */
public class AddressValidationFlowTest {

    private static final String ADDRESS = "/huntercodexs/arch-demo/service-postal-code/api/address";

    private MockMvc mockMvc;
    private AddressService addressService;

    @Before
    public void setUp() {
        addressService = mock(AddressService.class);
        AddressController controller = new AddressController();
        controller.addressService = addressService;
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .addPlaceholderValue("api.prefix", "/huntercodexs/arch-demo/service-postal-code/api")
                .setControllerAdvice(new CodexsResponserRequestHandler())
                .build();
    }

    private static String body(String postalCode) {
        return "{\"rulesCode\":\"XYZ12345\",\"postalCode\":\"" + postalCode + "\",\"webhook\":\"\"}";
    }

    @Test
    public void postalCodeOutsideTheFormatIsRejectedBeforeTheLookup() throws Exception {
        for (String invalid : new String[]{"abc", "1209000", "120900021", "12090-00", "../../x", "12090%2F02"}) {
            mockMvc.perform(post(ADDRESS).contentType(MediaType.APPLICATION_JSON).content(body(invalid)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value(409))
                    .andExpect(jsonPath("$.message").value("Missing Data [postalCode], please check the request"));
        }
        verifyZeroInteractions(addressService);
    }

    @Test
    public void missingFieldsAreNamed() throws Exception {
        mockMvc.perform(post(ADDRESS).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("[postalCode,rulesCode]")));
    }

    @Test
    public void postalCodeWithOrWithoutHyphenIsAccepted() throws Exception {
        when(addressService.getAddress(any(AddressRequestDto.class)))
                .thenReturn(ResponseEntity.ok(new AddressResponseDto()));
        for (String valid : new String[]{"12090002", "12090-002"}) {
            mockMvc.perform(post(ADDRESS).contentType(MediaType.APPLICATION_JSON).content(body(valid)))
                    .andExpect(status().isOk());
        }
        verify(addressService, times(2)).getAddress(any(AddressRequestDto.class));
    }
}
