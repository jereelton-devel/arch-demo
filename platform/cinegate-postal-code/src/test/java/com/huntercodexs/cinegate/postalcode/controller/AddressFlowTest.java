package com.huntercodexs.cinegate.postalcode.controller;

import com.huntercodexs.cinegate.postalcode.client.AddressClient;
import com.huntercodexs.cinegate.postalcode.config.cinegate.AliveController;
import com.huntercodexs.cinegate.postalcode.config.cinegate.AliveService;
import com.huntercodexs.cinegate.postalcode.config.codexsresponser.exception.CodexsResponserException;
import com.huntercodexs.cinegate.postalcode.config.codexsresponser.handler.CodexsResponserRequestHandler;
import com.huntercodexs.cinegate.postalcode.config.codexsresponser.settings.CodexsResponserSettings;
import com.huntercodexs.cinegate.postalcode.database.model.AddressEntity;
import com.huntercodexs.cinegate.postalcode.database.repository.AddressRepository;
import com.huntercodexs.cinegate.postalcode.dto.AddressResponseDto;
import com.huntercodexs.cinegate.postalcode.dto.RulesRequestDto;
import com.huntercodexs.cinegate.postalcode.dto.RulesResponseDto;
import com.huntercodexs.cinegate.postalcode.rules.RulesService;
import com.huntercodexs.cinegate.postalcode.service.AddressService;
import com.huntercodexs.cinegate.postalcode.service.SyncService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spec 002 (R7 e R1): POST /address in the legacy format (CodexsResponserDto), with the real AddressService,
 * SyncService and RulesService. Mocked: the RULES call (RestTemplate), the ViaCEP client and the cache (repository).
 * Spec 023: the lookup is always synchronous; a "webhook" field sent by an old caller is ignored.
 */
public class AddressFlowTest {

    private static final String PREFIX = "/huntercodexs/api/v1/cinegate";
    private static final String ADDRESS = PREFIX + "/address";
    private static final String RULES_URL = "http://localhost:33001/huntercodexs/api/v1/cinegate/check-rules";
    private static final String LOGIN = "cinegate:secret";

    private RestTemplate rulesRestTemplate;
    private AddressClient addressClient;
    private AddressRepository repository;
    private MockMvc mvc;

    /*The service gets the request through a Spring proxy; here the proxy reads the request MockMvc is handling*/
    private static HttpServletRequest currentRequest() {
        return (HttpServletRequest) Proxy.newProxyInstance(AddressFlowTest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class}, (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return method.getName().equals("equals") ? proxy == args[0]
                                : method.getName().equals("hashCode") ? System.identityHashCode(proxy)
                                : "current request proxy";
                    }
                    HttpServletRequest request =
                            ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
                    try {
                        return method.invoke(request, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    @Before
    public void setUp() {
        rulesRestTemplate = mock(RestTemplate.class);
        addressClient = mock(AddressClient.class);
        repository = mock(AddressRepository.class);

        RulesService rulesService = new RulesService();
        ReflectionTestUtils.setField(rulesService, "rulesUrl", RULES_URL);
        ReflectionTestUtils.setField(rulesService, "accessCode", "XYZ-123");
        ReflectionTestUtils.setField(rulesService, "httpServletRequest", currentRequest());
        ReflectionTestUtils.setField(rulesService, "restTemplate", rulesRestTemplate);

        SyncService syncService = new SyncService();
        ReflectionTestUtils.setField(syncService, "addressClient", addressClient);
        ReflectionTestUtils.setField(syncService, "addressRepository", repository);

        AddressService addressService = new AddressService();
        ReflectionTestUtils.setField(addressService, "serviceId", "CINEGATE-POSTAL-CODE");
        ReflectionTestUtils.setField(addressService, "rulesService", rulesService);
        ReflectionTestUtils.setField(addressService, "syncService", syncService);

        AddressController controller = new AddressController();
        controller.addressService = addressService;

        AliveService aliveService = new AliveService();
        ReflectionTestUtils.setField(aliveService, "basicAuthService", LOGIN);
        AliveController alive = new AliveController();
        ReflectionTestUtils.setField(alive, "aliveService", aliveService);

        mvc = MockMvcBuilders.standaloneSetup(controller, alive)
                .addPlaceholderValue("api.prefix", PREFIX)
                .setControllerAdvice(new CodexsResponserRequestHandler())
                .build();

        rules(true);
    }

    private void rules(boolean status) {
        RulesResponseDto response = new RulesResponseDto();
        response.setStatus(status);
        response.setMessage(status ? "Rules OK" : "Rules NOK");
        when(rulesRestTemplate.postForEntity(eq(RULES_URL), any(HttpEntity.class), eq(RulesResponseDto.class)))
                .thenReturn(ResponseEntity.ok(response));
    }

    private void rulesFail(RuntimeException error) {
        when(rulesRestTemplate.postForEntity(eq(RULES_URL), any(HttpEntity.class), eq(RulesResponseDto.class)))
                .thenThrow(error);
    }

    private static AddressEntity cached() {
        AddressEntity entity = new AddressEntity();
        entity.setId(7L);
        entity.setCep("12090002");
        entity.setLogradouro("Avenida Itália");
        entity.setBairro("Jardim das Nações");
        entity.setLocalidade("Taubaté");
        entity.setUf("SP");
        entity.setIbge("3554102");
        entity.setDdd("12");
        return entity;
    }

    private static AddressResponseDto viaCep(String cep) {
        AddressResponseDto dto = new AddressResponseDto();
        dto.setCep(cep);
        dto.setLogradouro("Avenida Itália");
        dto.setLocalidade("Taubaté");
        dto.setUf("SP");
        return dto;
    }

    private static String body(String postalCode) {
        return "{\"rulesCode\":\"XYZ12345\",\"postalCode\":\"" + postalCode + "\"}";
    }

    private ResultActions address(String body, String... headers) throws Exception {
        org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request =
                post(ADDRESS).contentType(MediaType.APPLICATION_JSON).content(body);
        for (int i = 0; i < headers.length; i += 2) {
            request.header(headers[i], headers[i + 1]);
        }
        return mvc.perform(request);
    }

    private static ResultActions legacyError(ResultActions result, int httpStatus, int errorCode, String message)
            throws Exception {
        return result.andExpect(status().is(httpStatus))
                .andExpect(jsonPath("$.errorCode").value(errorCode))
                .andExpect(jsonPath("$.message").value(message));
    }

    /* ---------- synchronous ---------- */

    @Test
    public void cachedPostalCodeDoesNotCallViaCep() throws Exception {
        when(repository.findByCep("12090002")).thenReturn(cached());
        address(body("12090-002"), "Authorization", "Bearer user-token", "Access-Code", "APP-WEB")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cep").value("12090002"))
                .andExpect(jsonPath("$.logradouro").value("Avenida Itália"))
                .andExpect(jsonPath("$.localidade").value("Taubaté"))
                .andExpect(jsonPath("$.uf").value("SP"))
                .andExpect(jsonPath("$.id").doesNotExist());
        verifyZeroInteractions(addressClient);
        verify(repository, never()).save(any());
    }

    @Test
    public void rulesAreCheckedThroughTheRouterWithTheReceivedCredentials() throws Exception {
        when(repository.findByCep("12090002")).thenReturn(cached());
        address(body("12090002"), "Authorization", "Bearer user-token", "Access-Code", "APP-WEB")
                .andExpect(status().isOk());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<RulesRequestDto>> entity = ArgumentCaptor.forClass(HttpEntity.class);
        verify(rulesRestTemplate).postForEntity(eq(RULES_URL), entity.capture(), eq(RulesResponseDto.class));
        assertEquals("Bearer user-token", entity.getValue().getHeaders().getFirst("Authorization"));
        assertEquals("APP-WEB", entity.getValue().getHeaders().getFirst("Access-Code"));
        assertEquals("CINEGATE-POSTAL-CODE", entity.getValue().getBody().getServiceId());
        assertEquals("XYZ12345", entity.getValue().getBody().getRulesCode());
    }

    @Test
    public void withoutAccessCodeTheConfiguredOneIsUsed() throws Exception {
        when(repository.findByCep("12090002")).thenReturn(cached());
        address(body("12090002")).andExpect(status().isOk());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<RulesRequestDto>> entity = ArgumentCaptor.forClass(HttpEntity.class);
        verify(rulesRestTemplate).postForEntity(eq(RULES_URL), entity.capture(), eq(RulesResponseDto.class));
        assertEquals("XYZ-123", entity.getValue().getHeaders().getFirst("Access-Code"));
        assertEquals(null, entity.getValue().getHeaders().getFirst("Authorization"));
    }

    @Test
    public void postalCodeOutOfTheCacheComesFromViaCepAndIsCached() throws Exception {
        when(addressClient.addressSearch("12090002")).thenReturn(ResponseEntity.ok(viaCep("12090-002")));
        address(body("12090-002"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cep").value("12090-002"))
                .andExpect(jsonPath("$.logradouro").value("Avenida Itália"));

        ArgumentCaptor<AddressEntity> saved = ArgumentCaptor.forClass(AddressEntity.class);
        verify(repository).save(saved.capture());
        assertEquals("12090002", saved.getValue().getCep());
        assertEquals("Taubaté", saved.getValue().getLocalidade());
    }

    @Test
    public void cacheFailureOnSaveStillAnswersTheAddress() throws Exception {
        when(addressClient.addressSearch("12090002")).thenReturn(ResponseEntity.ok(viaCep("12090-002")));
        when(repository.save(any(AddressEntity.class))).thenThrow(new IllegalStateException("db down"));
        address(body("12090002"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cep").value("12090-002"));
    }

    @Test
    public void unknownPostalCode() throws Exception {
        /*ViaCEP answers 200 {"erro": true}: no cep in the body*/
        when(addressClient.addressSearch("99999999")).thenReturn(ResponseEntity.ok(new AddressResponseDto()));
        legacyError(address(body("99999999")), 404, 120, "Address not found");
        verify(repository, never()).save(any());
    }

    @Test
    public void viaCepFailure() throws Exception {
        when(addressClient.addressSearch("12090002")).thenThrow(new CodexsResponserException(
                CodexsResponserSettings.codexsResponserExpectedErrors.SERVICE_ERROR_ADDRESS_CLIENT,
                "address search unavailable"));
        legacyError(address(body("12090002")), 500, 10,
                "[EXCEPTION] Occours an error an AddressClient: address search unavailable");
        verify(repository, never()).save(any());
    }

    @Test
    public void unexpectedErrorIsUnknown() throws Exception {
        when(repository.findByCep("12090002")).thenThrow(new IllegalStateException("Communications link failure"));
        legacyError(address(body("12090002")), 500, 999, "Unknown error");
    }

    /* ---------- RULES ---------- */

    @Test
    public void rulesRefusedBeforeAnyLookup() throws Exception {
        rules(false);
        legacyError(address(body("12090002")), 400, 140, "Rules is not OK");
        verifyZeroInteractions(repository, addressClient);
    }

    @Test
    public void rulesAccessDenied() throws Exception {
        rulesFail(new HttpClientErrorException(HttpStatus.UNAUTHORIZED));
        legacyError(address(body("12090002")), 401, 111, "Access Denied");
        verifyZeroInteractions(repository, addressClient);
    }

    @Test
    public void rulesUnavailable() throws Exception {
        rulesFail(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR));
        legacyError(address(body("12090002")), 500, 150, "Rules Server Contact Failed");

        rulesFail(new HttpClientErrorException(HttpStatus.FORBIDDEN));
        legacyError(address(body("12090002")), 500, 150, "Rules Server Contact Failed");

        rulesFail(new ResourceAccessException("Connection refused"));
        legacyError(address(body("12090002")), 500, 150, "Rules Server Contact Failed");
        verifyZeroInteractions(repository, addressClient);
    }

    /* ---------- always synchronous (spec 023) ---------- */

    @Test
    public void webhookFieldOfAnOldCallerIsIgnoredAndTheAnswerIsSynchronous() throws Exception {
        when(addressClient.addressSearch("12090002")).thenReturn(ResponseEntity.ok(viaCep("12090-002")));
        for (String webhook : new String[]{"http://203.0.113.10/hook", "http://127.0.0.1:8080/hook", "not a url", ""}) {
            address("{\"rulesCode\":\"XYZ12345\",\"postalCode\":\"12090-002\",\"webhook\":\"" + webhook + "\"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cep").value("12090-002"))
                    .andExpect(jsonPath("$.logradouro").value("Avenida Itália"));
        }
        /*the only outgoing calls are RULES and ViaCEP: nothing is sent to the webhook URL*/
        verify(rulesRestTemplate, times(4)).postForEntity(eq(RULES_URL), any(HttpEntity.class), eq(RulesResponseDto.class));
        verifyNoMoreInteractions(rulesRestTemplate);
        verify(addressClient, times(4)).addressSearch("12090002");
    }

    /* ---------- legacy errors of the handler ---------- */

    @Test
    public void otherMethodIsNotAllowed() throws Exception {
        mvc.perform(get(ADDRESS))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.errorCode").value(405))
                .andExpect(jsonPath("$.message").value("Request method 'GET' not supported"));
    }

    /* ---------- status check ---------- */

    @Test
    public void statusCheck() throws Exception {
        String credential = "Basic " + Base64.getEncoder().encodeToString(LOGIN.getBytes(StandardCharsets.UTF_8));
        mvc.perform(get(ADDRESS + "/cinegate-status").header("Authorization", credential))
                .andExpect(status().isOk())
                .andExpect(content().string("alive"));
        mvc.perform(get(ADDRESS + "/cinegate-status"))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
        verifyZeroInteractions(rulesRestTemplate);
    }
}
