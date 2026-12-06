package com.huntercodexs.cinegate.partnerintegration.controller;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.partnerintegration.config.router.RouterClient;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.BaseUrl;
import com.huntercodexs.cinegate.partnerintegration.domain.ConnectorType;
import com.huntercodexs.cinegate.partnerintegration.invoice.InvoiceBuyerDto;
import com.huntercodexs.cinegate.partnerintegration.invoice.InvoiceClient;
import com.huntercodexs.cinegate.partnerintegration.invoice.PartnerInvoiceDto;
import com.huntercodexs.cinegate.partnerintegration.invoice.PartnerInvoiceService;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spec 016 (R6): the partner reads the invoices issued on its behalf through CINEGATE-PARTNER-INTEGRATION, which calls
 * the internal routes of CINEGATE-INVOICE with the internal account. Real service and InvoiceClient; RouterClient and
 * the partner repository mocked.
 */
public class PartnerInvoiceFlowTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    private static final String PREFIX = "/huntercodexs/api/v1/cinegate";
    private static final String INVOICES = PREFIX + "/partners/me/invoices";
    private static final String INTERNAL = "/huntercodexs/api/v1/cinegate/internal/invoices";

    private RouterClient routerClient;
    private MockMvc mvc;

    @Before
    public void setUp() {
        routerClient = mock(RouterClient.class);
        PartnerRepository partners = mock(PartnerRepository.class);
        PartnerEntity partner = PartnerEntity.register("CINE-DEMO", "Cine Demo", BaseUrl.of("http://localhost:33010"),
                ConnectorType.SIMULATOR);
        ReflectionTestUtils.setField(partner, "id", 1L);
        ReflectionTestUtils.setField(partner, "publicId", uuid(1));
        when(partners.findByCode("CINE-DEMO")).thenReturn(Optional.of(partner));
        when(partners.findByCode("CINE-GONE")).thenReturn(Optional.empty());

        InvoiceClient client = new InvoiceClient();
        ReflectionTestUtils.setField(client, "routerClient", routerClient);
        PartnerInvoiceController controller = new PartnerInvoiceController(new PartnerInvoiceService(partners, client));
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .addPlaceholderValue("api.prefix", PREFIX)
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();
    }

    private static PartnerInvoiceDto invoice(long id, long orderId, String document) {
        PartnerInvoiceDto dto = new PartnerInvoiceDto();
        dto.setId(uuid(id));
        dto.setOrderId(uuid(orderId));
        dto.setPartnerId(uuid(1));
        dto.setAmount(new BigDecimal("48.00"));
        dto.setNumber("SIM-2026-ABCDEF1" + id);
        if (document != null) {
            InvoiceBuyerDto buyer = new InvoiceBuyerDto();
            buyer.setName("Maria Souza");
            buyer.setDocument(document);
            dto.setBuyer(buyer);
        }
        return dto;
    }

    private static HttpClientErrorException error(HttpStatus status, int errorCode) {
        String body = "{\"errorCode\":" + errorCode + ",\"message\":\"m\"}";
        return new HttpClientErrorException(status, status.getReasonPhrase(), new HttpHeaders(),
                body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String partnerCode) throws Exception {
        return mvc.perform(partnerCode == null ? request : request.header("X-Partner-Code", partnerCode));
    }

    private static ResultActions failure(ResultActions result, int status, int code) throws Exception {
        return result.andExpect(status().is(status)).andExpect(jsonPath("$.errorCode").value(code));
    }

    @Test
    public void listWithTheBuyerMasked() throws Exception {
        when(routerClient.exchangeInternal(eq(HttpMethod.GET), eq(INTERNAL + "?partnerId={partnerId}"), isNull(),
                eq(PartnerInvoiceDto[].class), eq(uuid(1))))
                .thenReturn(ResponseEntity.ok(new PartnerInvoiceDto[]{invoice(1, 10, "***.982.247-**"), invoice(2, 11, null)}));
        call(get(INVOICES), "CINE-DEMO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].orderId").value(uuid(10)))
                .andExpect(jsonPath("$[0].buyer.document").value("***.982.247-**"))
                .andExpect(jsonPath("$[1].buyer").doesNotExist());

        when(routerClient.exchangeInternal(eq(HttpMethod.GET), eq(INTERNAL + "?partnerId={partnerId}&orderId={orderId}"),
                isNull(), eq(PartnerInvoiceDto[].class), eq(uuid(1)), eq(uuid(10))))
                .thenReturn(ResponseEntity.ok(new PartnerInvoiceDto[]{invoice(1, 10, "***.982.247-**")}));
        call(get(INVOICES).param("orderId", uuid(10)), "CINE-DEMO").andExpect(jsonPath("$.length()").value(1));
        verify(routerClient, never()).exchange(any(), any(), any(), any(), any());
    }

    @Test
    public void detailWithTheCompleteBuyerForTheIssuingPartner() throws Exception {
        when(routerClient.exchangeInternal(eq(HttpMethod.GET), eq(INTERNAL + "/{id}/full?partnerId={partnerId}"), isNull(),
                eq(PartnerInvoiceDto.class), eq(uuid(1)), eq(uuid(1))))
                .thenReturn(ResponseEntity.ok(invoice(1, 10, "52998224725")));
        call(get(INVOICES + "/" + uuid(1)), "CINE-DEMO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value("SIM-2026-ABCDEF11"))
                .andExpect(jsonPath("$.buyer.name").value("Maria Souza"))
                .andExpect(jsonPath("$.buyer.document").value("52998224725"));
    }

    @Test
    public void invoiceOfAnotherPartnerIsNotFound() throws Exception {
        when(routerClient.exchangeInternal(eq(HttpMethod.GET), eq(INTERNAL + "/{id}/full?partnerId={partnerId}"), isNull(),
                eq(PartnerInvoiceDto.class), eq(uuid(2)), eq(uuid(1)))).thenThrow(error(HttpStatus.NOT_FOUND, 7001));
        failure(call(get(INVOICES + "/" + uuid(2)), "CINE-DEMO"), 404, 8012)
                .andExpect(jsonPath("$.message").value("Invoice not found"));
    }

    @Test
    public void onlyPartnerCredentials() throws Exception {
        failure(call(get(INVOICES), null), 403, 8008);
        failure(call(get(INVOICES + "/" + uuid(1)), null), 403, 8008);
        failure(call(get(INVOICES), "CINE-GONE"), 403, 8008);
        failure(call(get(INVOICES), "bad code!"), 400, 8000);
        verifyZeroInteractions(routerClient);
    }

    @Test
    public void validation() throws Exception {
        failure(call(get(INVOICES).param("orderId", "0"), "CINE-DEMO"), 400, 8000)
                .andExpect(jsonPath("$.message", containsString("invalid orderId: 0")));
        failure(call(get(INVOICES).param("orderId", "x"), "CINE-DEMO"), 400, 8000);
        call(get(INVOICES + "/abc"), "CINE-DEMO").andExpect(status().isNotFound());
        verifyZeroInteractions(routerClient);
    }

    @Test
    public void invoiceServiceFailures() throws Exception {
        when(routerClient.exchangeInternal(eq(HttpMethod.GET), eq(INTERNAL + "?partnerId={partnerId}"), isNull(),
                eq(PartnerInvoiceDto[].class), eq(uuid(1)))).thenThrow(new ResourceAccessException("down"));
        failure(call(get(INVOICES), "CINE-DEMO"), 502, 8013);
        when(routerClient.exchangeInternal(eq(HttpMethod.GET), eq(INTERNAL + "/{id}/full?partnerId={partnerId}"), isNull(),
                eq(PartnerInvoiceDto.class), eq(uuid(1)), eq(uuid(1))))
                .thenThrow(error(HttpStatus.FORBIDDEN, 50011))
                .thenThrow(error(HttpStatus.NOT_FOUND, 9999))
                .thenReturn(ResponseEntity.ok().build());
        failure(call(get(INVOICES + "/" + uuid(1)), "CINE-DEMO"), 502, 8013).andExpect(content().string(not(containsString("50011"))));
        failure(call(get(INVOICES + "/" + uuid(1)), "CINE-DEMO"), 502, 8013);
        failure(call(get(INVOICES + "/" + uuid(1)), "CINE-DEMO"), 502, 8013);
    }
}
