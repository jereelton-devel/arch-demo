package com.huntercodexs.cinegate.invoice.controller;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.huntercodexs.cinegate.invoice.config.cinegate.AliveController;
import com.huntercodexs.cinegate.invoice.config.cinegate.AliveService;
import com.huntercodexs.cinegate.invoice.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.invoice.database.model.InvoiceEntity;
import com.huntercodexs.cinegate.invoice.database.model.PersonalDataAccessLogEntity;
import com.huntercodexs.cinegate.invoice.database.repository.InvoiceRepository;
import com.huntercodexs.cinegate.invoice.database.repository.PersonalDataAccessLogRepository;
import com.huntercodexs.cinegate.invoice.domain.OrderId;
import com.huntercodexs.cinegate.invoice.domain.PartnerId;
import com.huntercodexs.cinegate.invoice.issuer.InvoiceIssuer;
import com.huntercodexs.cinegate.invoice.issuer.SimulatedInvoiceIssuer;
import com.huntercodexs.cinegate.invoice.service.InvoiceService;
import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.mockito.ArgumentMatchers.anyString;
import static org.hamcrest.Matchers.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spec 002 (R11 e R1): /invoices with the real InvoiceService and the simulated issuer (SIMULADOR) over an
 * in-memory repository. Called by CINEGATE-ORDER after the payment (repetition -> 7002, reused by the ORDER).
 * Spec 016: optional buyer ("CPF na nota", masked in the responses) and the internal route of the issuing partner
 * (complete CPF, access recorded).
 */
public class InvoiceFlowTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    private static final String PREFIX = "/huntercodexs/api/v1/cinegate";
    private static final String INVOICES = PREFIX + "/invoices";
    private static final String INTERNAL = PREFIX + "/internal/invoices";
    private static final String BUYER = "\"buyer\":{\"name\":\"Maria Souza\",\"document\":\"529.982.247-25\"}";
    private static final String LOGIN = "cinegate:secret";

    private final Map<Long, InvoiceEntity> table = new TreeMap<>();
    private InvoiceRepository repository;
    private InvoiceIssuer issuer;
    private final List<PersonalDataAccessLogEntity> accessLog = new ArrayList<>();
    private PersonalDataAccessLogRepository accessLogRepository;
    private MockMvc mvc;

    @Before
    public void setUp() {
        repository = mock(InvoiceRepository.class);
        when(repository.save(any(InvoiceEntity.class))).thenAnswer(i -> {
            InvoiceEntity entity = i.getArgument(0);
            if (entity.getId() == null) {
                ReflectionTestUtils.setField(entity, "id", table.size() + 1L);
                ReflectionTestUtils.setField(entity, "publicId", uuid(table.size() + 1L));
            }
            table.put(entity.getId(), entity);
            return entity;
        });
        when(repository.existsByOrderId(any(OrderId.class)))
                .thenAnswer(i -> table.values().stream().anyMatch(v -> v.getOrderId().equals(i.getArgument(0))));
        when(repository.findByPublicId(anyString())).thenAnswer(i -> table.values().stream()
                .filter(v -> v.getPublicId().equals(i.getArgument(0))).findFirst());
        when(repository.findAllByOrderByIdAsc()).thenAnswer(i -> new ArrayList<>(table.values()));
        when(repository.findByPartnerIdOrderByIdAsc(any(PartnerId.class))).thenAnswer(i -> {
            List<InvoiceEntity> found = new ArrayList<>();
            table.values().stream().filter(v -> v.getPartnerId().equals(i.getArgument(0))).forEach(found::add);
            return found;
        });
        when(repository.findByPartnerIdAndOrderIdOrderByIdAsc(any(PartnerId.class), any(OrderId.class))).thenAnswer(i -> {
            List<InvoiceEntity> found = new ArrayList<>();
            table.values().stream().filter(v -> v.getPartnerId().equals(i.getArgument(0))
                    && v.getOrderId().equals(i.getArgument(1))).forEach(found::add);
            return found;
        });
        when(repository.findByOrderIdOrderByIdAsc(any(OrderId.class))).thenAnswer(i -> {
            List<InvoiceEntity> found = new ArrayList<>();
            table.values().stream().filter(v -> v.getOrderId().equals(i.getArgument(0))).forEach(found::add);
            return found;
        });
        issuer = spy(new SimulatedInvoiceIssuer());
        accessLogRepository = mock(PersonalDataAccessLogRepository.class);
        when(accessLogRepository.save(any(PersonalDataAccessLogEntity.class))).thenAnswer(i -> {
            accessLog.add(i.getArgument(0));
            return i.getArgument(0);
        });

        InvoiceService service = new InvoiceService();
        ReflectionTestUtils.setField(service, "repository", repository);
        ReflectionTestUtils.setField(service, "issuer", issuer);
        ReflectionTestUtils.setField(service, "accessLog", accessLogRepository);
        InvoiceController controller = new InvoiceController();
        ReflectionTestUtils.setField(controller, "service", service);
        InternalInvoiceController internal = new InternalInvoiceController();
        ReflectionTestUtils.setField(internal, "service", service);

        AliveService aliveService = new AliveService();
        ReflectionTestUtils.setField(aliveService, "basicAuthService", LOGIN);
        AliveController alive = new AliveController();
        ReflectionTestUtils.setField(alive, "aliveService", aliveService);

        mvc = MockMvcBuilders.standaloneSetup(controller, internal, alive)
                .addPlaceholderValue("api.prefix", PREFIX)
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new StringHttpMessageConverter(), new MappingJackson2HttpMessageConverter(
                        Jackson2ObjectMapperBuilder.json().featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();
    }

    private ResultActions issue(String json) throws Exception {
        return mvc.perform(post(INVOICES).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /*public id (spec 025); 0 stands for an invalid id*/
    private static String ref(long n) {
        return n == 0 ? "0" : uuid(n);
    }

    private static String invoice(long orderId, String amount, String description) {
        return "{\"orderId\":\"" + ref(orderId) + "\",\"partnerId\":\"" + uuid(1) + "\",\"amount\":" + amount
                + (description == null ? "" : ",\"description\":\"" + description + "\"") + "}";
    }

    private static ResultActions error(ResultActions result, int status, int code) throws Exception {
        return result.andExpect(status().is(status)).andExpect(jsonPath("$.errorCode").value(code));
    }

    /* ---------- issue ---------- */

    @Test
    public void issueOnBehalfOfThePartner() throws Exception {
        issue(invoice(10, "57.6", "Ingressos - O Ultimo Algoritmo"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("00000000-0000-4000-8000-000000000001"))
                .andExpect(jsonPath("$.orderId").value("00000000-0000-4000-8000-000000000010"))
                .andExpect(jsonPath("$.partnerId").value("00000000-0000-4000-8000-000000000001"))
                .andExpect(jsonPath("$.amount").value(57.6))
                .andExpect(jsonPath("$.description").value("Ingressos - O Ultimo Algoritmo"))
                .andExpect(jsonPath("$.number", org.hamcrest.Matchers.startsWith("SIM-")))
                .andExpect(jsonPath("$.verificationCode").isString())
                .andExpect(jsonPath("$.issuedAt").isString());
        assertTrue(table.get(1L).getNumber().value().matches("SIM-\\d{4}-[0-9A-F]{8}"));
        assertTrue(table.get(1L).getVerificationCode().matches("[0-9A-F]{12}"));
        assertEquals("57.60", table.get(1L).getAmount().amount().toPlainString());
        assertEquals(0, table.get(1L).getIssuedAt().getNano());
    }

    @Test
    public void defaultDescription() throws Exception {
        issue(invoice(10, "32.00", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Ingressos de cinema - pedido " + uuid(10)));
        issue(invoice(11, "32.00", "  "))
                .andExpect(jsonPath("$.description").value("Ingressos de cinema - pedido " + uuid(11)));
    }

    @Test
    public void oneInvoicePerOrder() throws Exception {
        issue(invoice(10, "32.00", null)).andExpect(status().isCreated());
        error(issue(invoice(10, "32.00", null)), 409, 7002)
                .andExpect(jsonPath("$.message").value("The order already has an invoice"));
        verify(issuer, times(1)).issue(any());
        assertEquals(1, table.size());
    }

    @Test
    public void concurrentIssueOfTheSameOrder() throws Exception {
        when(repository.save(any(InvoiceEntity.class))).thenThrow(new DataIntegrityViolationException("uk_invoices_order"));
        error(issue(invoice(10, "32.00", null)), 409, 7002);
    }

    @Test
    public void issueValidation() throws Exception {
        error(issue("{}"), 400, 7000)
                .andExpect(jsonPath("$.message").value("Invalid data, please check the request [amount, orderId, partnerId]"));
        error(issue(invoice(0, "32.00", null)), 400, 7000).andExpect(jsonPath("$.message", containsString("[orderId]")));
        error(issue(invoice(10, "0.00", null)), 400, 7000).andExpect(jsonPath("$.message", containsString("[amount]")));
        error(issue(invoice(10, "-1", null)), 400, 7000);
        error(issue(invoice(10, "10.001", null)), 400, 7000).andExpect(jsonPath("$.message", containsString("[amount]")));
        error(issue(invoice(10, "123456789.00", null)), 400, 7000);
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 201; i++) {
            longText.append('x');
        }
        error(issue(invoice(10, "32.00", longText.toString())), 400, 7000)
                .andExpect(jsonPath("$.message", containsString("[description]")));
        error(issue("{\"orderId\":\"x\"}"), 400, 7000);
        verifyZeroInteractions(issuer);
        assertTrue(table.isEmpty());
    }

    /* ---------- buyer on the invoice (spec 016) ---------- */

    private static String invoiceWithBuyer(long orderId, long partnerId, String buyer) {
        return "{\"orderId\":\"" + ref(orderId) + "\",\"partnerId\":\"" + ref(partnerId) + "\",\"amount\":32.00," + buyer + "}";
    }

    @Test
    public void withoutBuyerNoPersonalData() throws Exception {
        issue(invoice(10, "32.00", null)).andExpect(status().isCreated()).andExpect(jsonPath("$.buyer").doesNotExist());
        assertEquals(null, table.get(1L).getBuyerDocument());
        assertEquals(null, table.get(1L).getBuyerName());
    }

    @Test
    public void buyerIsKeptAndMaskedInTheResponses() throws Exception {
        issue(invoiceWithBuyer(10, 1, BUYER))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.buyer.name").value("Maria Souza"))
                .andExpect(jsonPath("$.buyer.document").value("***.982.247-**"))
                .andExpect(content().string(not(containsString("52998224725"))))
                .andExpect(content().string(not(containsString("529.982.247-25"))));
        assertEquals("52998224725", table.get(1L).getBuyerDocument().value());
        assertEquals("Maria Souza", table.get(1L).getBuyerName());

        mvc.perform(get(INVOICES + "/00000000-0000-4000-8000-000000000001")).andExpect(jsonPath("$.buyer.document").value("***.982.247-**"));
        mvc.perform(get(INVOICES)).andExpect(jsonPath("$[0].buyer.document").value("***.982.247-**"));
        mvc.perform(get(INVOICES).param("orderId", "00000000-0000-4000-8000-000000000010")).andExpect(jsonPath("$[0].buyer.document").value("***.982.247-**"));
        assertTrue(accessLog.isEmpty());
    }

    @Test
    public void buyerValidation() throws Exception {
        error(issue(invoiceWithBuyer(10, 1, "\"buyer\":{\"name\":\"Maria\",\"document\":\"52998224726\"}")), 400, 7000)
                .andExpect(jsonPath("$.message").value("Invalid data, please check the request [Invalid CPF]"));
        error(issue(invoiceWithBuyer(10, 1, "\"buyer\":{\"name\":\"Maria\",\"document\":\"1234\"}")), 400, 7000)
                .andExpect(jsonPath("$.message", containsString("CPF must have 11 digits")));
        error(issue(invoiceWithBuyer(10, 1, "\"buyer\":{}")), 400, 7000)
                .andExpect(jsonPath("$.message").value("Invalid data, please check the request [buyer.document, buyer.name]"));
        error(issue(invoiceWithBuyer(10, 1, "\"buyer\":{\"name\":\" \",\"document\":\"529.982.247-25\"}")), 400, 7000)
                .andExpect(jsonPath("$.message", containsString("[buyer.name]")));
        verifyZeroInteractions(issuer);
        assertTrue(table.isEmpty());
    }

    /* ---------- internal: invoice of the issuing partner (spec 016, R6/R7) ---------- */

    @Test
    public void issuingPartnerSeesTheCompleteBuyerAndTheAccessIsRecorded() throws Exception {
        issue(invoiceWithBuyer(10, 1, BUYER)).andExpect(status().isCreated());

        mvc.perform(get(INTERNAL + "/00000000-0000-4000-8000-000000000001/full").param("partnerId", "00000000-0000-4000-8000-000000000001").header("Access-Code", "SYS-INTERNAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("00000000-0000-4000-8000-000000000001"))
                .andExpect(jsonPath("$.partnerId").value("00000000-0000-4000-8000-000000000001"))
                .andExpect(jsonPath("$.number").isString())
                .andExpect(jsonPath("$.buyer.name").value("Maria Souza"))
                .andExpect(jsonPath("$.buyer.document").value("52998224725"));

        assertEquals(1, accessLog.size());
        PersonalDataAccessLogEntity entry = accessLog.get(0);
        assertEquals("SYS-INTERNAL", entry.getAccessCode());
        assertEquals(uuid(1), entry.getRequesterPartnerId());
        assertEquals("INVOICE", entry.getSubjectType());
        assertEquals(Long.valueOf(1), entry.getSubjectId());
        assertEquals("PARTNER_OWN_INVOICE", entry.getPurpose());
        assertEquals(0, entry.getAccessedAt().getNano());
    }

    @Test
    public void otherPartnerDoesNotSeeTheInvoice() throws Exception {
        issue(invoiceWithBuyer(10, 1, BUYER)).andExpect(status().isCreated());
        error(mvc.perform(get(INTERNAL + "/00000000-0000-4000-8000-000000000001/full").param("partnerId", "00000000-0000-4000-8000-000000000002")), 404, 7001)
                .andExpect(jsonPath("$.message").value("Invoice not found"))
                .andExpect(content().string(not(containsString("52998224725"))));
        error(mvc.perform(get(INTERNAL + "/00000000-0000-4000-8000-000000000099/full").param("partnerId", "00000000-0000-4000-8000-000000000001")), 404, 7001);
        assertTrue(accessLog.isEmpty());
    }

    @Test
    public void invoiceWithoutBuyerIsNotRecorded() throws Exception {
        issue(invoice(10, "32.00", null)).andExpect(status().isCreated());
        mvc.perform(get(INTERNAL + "/00000000-0000-4000-8000-000000000001/full").param("partnerId", "00000000-0000-4000-8000-000000000001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buyer").doesNotExist());
        assertTrue(accessLog.isEmpty());
    }

    @Test
    public void partnerListsOnlyItsInvoicesWithTheBuyerMasked() throws Exception {
        issue(invoiceWithBuyer(10, 1, BUYER)).andExpect(status().isCreated());
        issue(invoice(11, "32.00", null)).andExpect(status().isCreated());
        issue(invoiceWithBuyer(12, 2, BUYER)).andExpect(status().isCreated());

        mvc.perform(get(INTERNAL).param("partnerId", "00000000-0000-4000-8000-000000000001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].orderId").value("00000000-0000-4000-8000-000000000010"))
                .andExpect(jsonPath("$[0].buyer.document").value("***.982.247-**"))
                .andExpect(jsonPath("$[1].orderId").value("00000000-0000-4000-8000-000000000011"))
                .andExpect(jsonPath("$[1].buyer").doesNotExist())
                .andExpect(content().string(not(containsString("52998224725"))));
        mvc.perform(get(INTERNAL).param("partnerId", "00000000-0000-4000-8000-000000000001").param("orderId", "00000000-0000-4000-8000-000000000010")).andExpect(jsonPath("$", hasSize(1)));
        /*order of another partner: empty, as if it did not exist*/
        mvc.perform(get(INTERNAL).param("partnerId", "00000000-0000-4000-8000-000000000001").param("orderId", "00000000-0000-4000-8000-000000000012")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get(INTERNAL).param("partnerId", "00000000-0000-4000-8000-000000000002"))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].orderId").value("00000000-0000-4000-8000-000000000012"));
        error(mvc.perform(get(INTERNAL)), 400, 7000);
        error(mvc.perform(get(INTERNAL).param("partnerId", "0")), 400, 7000);
        assertTrue(accessLog.isEmpty());
    }

    @Test
    public void internalRouteValidation() throws Exception {
        error(mvc.perform(get(INTERNAL + "/00000000-0000-4000-8000-000000000001/full")), 400, 7000);
        error(mvc.perform(get(INTERNAL + "/00000000-0000-4000-8000-000000000001/full").param("partnerId", "0")), 400, 7000)
                .andExpect(jsonPath("$.message", containsString("invalid partnerId: 0")));
        error(mvc.perform(get(INTERNAL + "/00000000-0000-4000-8000-000000000001/full").param("partnerId", "x")), 400, 7000);
        mvc.perform(get(INTERNAL + "/abc/full").param("partnerId", "00000000-0000-4000-8000-000000000001")).andExpect(status().isNotFound());
        verifyZeroInteractions(accessLogRepository);
    }

    /* ---------- read ---------- */

    @Test
    public void listAllOrByOrderAndGetOne() throws Exception {
        issue(invoice(10, "32.00", null)).andExpect(status().isCreated());
        issue(invoice(11, "64.00", null)).andExpect(status().isCreated());

        mvc.perform(get(INVOICES)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get(INVOICES).param("orderId", "00000000-0000-4000-8000-000000000011"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].amount").value(64.0));
        mvc.perform(get(INVOICES).param("orderId", "00000000-0000-4000-8000-000000000099")).andExpect(jsonPath("$", hasSize(0)));
        /*spec 025: the value object refuses anything that is not a public id (UUID)*/
        error(mvc.perform(get(INVOICES).param("orderId", "0")), 400, 7000)
                .andExpect(jsonPath("$.message", containsString("invalid orderId: 0")));
        error(mvc.perform(get(INVOICES).param("orderId", "x")), 400, 7000);

        mvc.perform(get(INVOICES + "/00000000-0000-4000-8000-000000000002")).andExpect(status().isOk()).andExpect(jsonPath("$.orderId").value("00000000-0000-4000-8000-000000000011"));
        error(mvc.perform(get(INVOICES + "/00000000-0000-4000-8000-000000000099")), 404, 7001).andExpect(jsonPath("$.message").value("Invoice not found"));
        mvc.perform(get(INVOICES + "/abc")).andExpect(status().isNotFound());
    }

    /* ---------- generic errors and status check ---------- */

    @Test
    public void invoicesCannotBeChangedOrRemoved() throws Exception {
        error(mvc.perform(delete(INVOICES + "/00000000-0000-4000-8000-000000000001")), 405, 405);
        error(mvc.perform(put(INVOICES + "/00000000-0000-4000-8000-000000000001")), 405, 405);
    }

    @Test
    public void unexpectedErrorIsUnknown() throws Exception {
        when(repository.findByPublicId(anyString())).thenThrow(new IllegalStateException("Communications link failure"));
        error(mvc.perform(get(INVOICES + "/00000000-0000-4000-8000-000000000001")), 500, 7099).andExpect(jsonPath("$.message").value("Unknown error"));
    }

    @Test
    public void statusCheck() throws Exception {
        String credential = "Basic " + Base64.getEncoder().encodeToString(LOGIN.getBytes(StandardCharsets.UTF_8));
        for (String path : new String[]{"/invoices", "/invoices/00000000-0000-4000-8000-000000000001", "/internal/invoices", "/internal/invoices/00000000-0000-4000-8000-000000000001/full"}) {
            mvc.perform(get(PREFIX + path + "/cinegate-status").header("Authorization", credential))
                    .andExpect(status().isOk())
                    .andExpect(content().string("alive"));
            mvc.perform(get(PREFIX + path + "/cinegate-status"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
        }
        verifyZeroInteractions(repository, issuer, accessLogRepository);
    }
}
