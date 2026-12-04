package com.huntercodexs.archdemo.postalcode.controller;

import com.huntercodexs.archdemo.postalcode.client.AddressClient;
import com.huntercodexs.archdemo.postalcode.config.archdemo.AliveController;
import com.huntercodexs.archdemo.postalcode.config.archdemo.AliveService;
import com.huntercodexs.archdemo.postalcode.config.codexsresponser.exception.CodexsResponserException;
import com.huntercodexs.archdemo.postalcode.config.codexsresponser.handler.CodexsResponserRequestHandler;
import com.huntercodexs.archdemo.postalcode.config.codexsresponser.settings.CodexsResponserSettings;
import com.huntercodexs.archdemo.postalcode.database.model.AddressEntity;
import com.huntercodexs.archdemo.postalcode.database.repository.AddressRepository;
import com.huntercodexs.archdemo.postalcode.dto.AddressResponseDto;
import com.huntercodexs.archdemo.postalcode.dto.RulesRequestDto;
import com.huntercodexs.archdemo.postalcode.dto.RulesResponseDto;
import com.huntercodexs.archdemo.postalcode.rules.RulesService;
import com.huntercodexs.archdemo.postalcode.service.AddressService;
import com.huntercodexs.archdemo.postalcode.service.AsyncService;
import com.huntercodexs.archdemo.postalcode.service.SyncService;
import com.huntercodexs.archdemo.postalcode.service.WebhookValidator;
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

import static org.hamcrest.Matchers.nullValue;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spec 002 (R7 e R1): POST /address in the legacy format (CodexsResponserDto), with the real AddressService,
 * SyncService, RulesService and WebhookValidator. Mocked: the RULES call (RestTemplate), the ViaCEP client, the cache
 * (repository) and the AsyncService (its @Async run is not part of the HTTP answer).
 */
public class AddressFlowTest {

    private static final String PREFIX = "/huntercodexs/arch-demo/service-postal-code/api";
    private static final String ADDRESS = PREFIX + "/address";
    private static final String RULES_URL = "http://localhost:33001/huntercodexs/arch-demo/service-rules/api/check-rules";
    private static final String LOGIN = "arch-demo:secret";

    private RestTemplate rulesRestTemplate;
    private AddressClient addressClient;
    private AddressRepository repository;
    private AsyncService asyncService;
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
        asyncService = mock(AsyncService.class);

        RulesService rulesService = new RulesService();
        ReflectionTestUtils.setField(rulesService, "rulesUrl", RULES_URL);
        ReflectionTestUtils.setField(rulesService, "accessCode", "XYZ-123");
        ReflectionTestUtils.setField(rulesService, "httpServletRequest", currentRequest());
        ReflectionTestUtils.setField(rulesService, "restTemplate", rulesRestTemplate);

        SyncService syncService = new SyncService();
        ReflectionTestUtils.setField(syncService, "addressClient", addressClient);
        ReflectionTestUtils.setField(syncService, "addressRepository", repository);

        WebhookValidator webhookValidator = new WebhookValidator();
        ReflectionTestUtils.setField(webhookValidator, "blockPrivateNetwork", true);

        AddressService addressService = new AddressService();
        ReflectionTestUtils.setField(addressService, "serviceId", "SERVICE-POSTAL-CODE");
        ReflectionTestUtils.setField(addressService, "rulesService", rulesService);
        ReflectionTestUtils.setField(addressService, "syncService", syncService);
        ReflectionTestUtils.setField(addressService, "asyncService", asyncService);
        ReflectionTestUtils.setField(addressService, "webhookValidator", webhookValidator);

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

    private static String body(String postalCode, String webhook) {
        return "{\"rulesCode\":\"XYZ12345\",\"postalCode\":\"" + postalCode + "\""
                + (webhook == null ? "" : ",\"webhook\":\"" + webhook + "\"") + "}";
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
        address(body("12090-002", ""), "Authorization", "Bearer user-token", "Access-Code", "APP-WEB")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cep").value("12090002"))
                .andExpect(jsonPath("$.logradouro").value("Avenida Itália"))
                .andExpect(jsonPath("$.localidade").value("Taubaté"))
                .andExpect(jsonPath("$.uf").value("SP"))
                .andExpect(jsonPath("$.id").doesNotExist());
        verifyZeroInteractions(addressClient, asyncService);
        verify(repository, never()).save(any());
    }

    @Test
    public void rulesAreCheckedThroughTheRouterWithTheReceivedCredentials() throws Exception {
        when(repository.findByCep("12090002")).thenReturn(cached());
        address(body("12090002", null), "Authorization", "Bearer user-token", "Access-Code", "APP-WEB")
                .andExpect(status().isOk());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<RulesRequestDto>> entity = ArgumentCaptor.forClass(HttpEntity.class);
        verify(rulesRestTemplate).postForEntity(eq(RULES_URL), entity.capture(), eq(RulesResponseDto.class));
        assertEquals("Bearer user-token", entity.getValue().getHeaders().getFirst("Authorization"));
        assertEquals("APP-WEB", entity.getValue().getHeaders().getFirst("Access-Code"));
        assertEquals("SERVICE-POSTAL-CODE", entity.getValue().getBody().getServiceId());
        assertEquals("XYZ12345", entity.getValue().getBody().getRulesCode());
    }

    @Test
    public void withoutAccessCodeTheConfiguredOneIsUsed() throws Exception {
        when(repository.findByCep("12090002")).thenReturn(cached());
        address(body("12090002", null)).andExpect(status().isOk());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<RulesRequestDto>> entity = ArgumentCaptor.forClass(HttpEntity.class);
        verify(rulesRestTemplate).postForEntity(eq(RULES_URL), entity.capture(), eq(RulesResponseDto.class));
        assertEquals("XYZ-123", entity.getValue().getHeaders().getFirst("Access-Code"));
        assertEquals(null, entity.getValue().getHeaders().getFirst("Authorization"));
    }

    @Test
    public void postalCodeOutOfTheCacheComesFromViaCepAndIsCached() throws Exception {
        when(addressClient.addressSearch("12090002")).thenReturn(ResponseEntity.ok(viaCep("12090-002")));
        address(body("12090-002", null))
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
        address(body("12090002", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cep").value("12090-002"));
    }

    @Test
    public void unknownPostalCode() throws Exception {
        /*ViaCEP answers 200 {"erro": true}: no cep in the body*/
        when(addressClient.addressSearch("99999999")).thenReturn(ResponseEntity.ok(new AddressResponseDto()));
        legacyError(address(body("99999999", null)), 404, 120, "Address not found");
        verify(repository, never()).save(any());
    }

    @Test
    public void viaCepFailure() throws Exception {
        when(addressClient.addressSearch("12090002")).thenThrow(new CodexsResponserException(
                CodexsResponserSettings.codexsResponserExpectedErrors.SERVICE_ERROR_ADDRESS_CLIENT,
                "address search unavailable"));
        legacyError(address(body("12090002", null)), 500, 10,
                "[EXCEPTION] Occours an error an AddressClient: address search unavailable");
        verify(repository, never()).save(any());
    }

    @Test
    public void unexpectedErrorIsUnknown() throws Exception {
        when(repository.findByCep("12090002")).thenThrow(new IllegalStateException("Communications link failure"));
        legacyError(address(body("12090002", null)), 500, 999, "Unknown error");
    }

    /* ---------- RULES ---------- */

    @Test
    public void rulesRefusedBeforeAnyLookup() throws Exception {
        rules(false);
        legacyError(address(body("12090002", null)), 400, 140, "Rules is not OK");
        legacyError(address(body("12090002", "http://203.0.113.10/hook")), 400, 140, "Rules is not OK");
        verifyZeroInteractions(repository, addressClient, asyncService);
    }

    @Test
    public void rulesAccessDenied() throws Exception {
        rulesFail(new HttpClientErrorException(HttpStatus.UNAUTHORIZED));
        legacyError(address(body("12090002", null)), 401, 111, "Access Denied");
        verifyZeroInteractions(repository, addressClient);
    }

    @Test
    public void rulesUnavailable() throws Exception {
        rulesFail(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR));
        legacyError(address(body("12090002", null)), 500, 150, "Rules Server Contact Failed");

        rulesFail(new HttpClientErrorException(HttpStatus.FORBIDDEN));
        legacyError(address(body("12090002", null)), 500, 150, "Rules Server Contact Failed");

        rulesFail(new ResourceAccessException("Connection refused"));
        legacyError(address(body("12090002", null)), 500, 150, "Rules Server Contact Failed");
        verifyZeroInteractions(repository, addressClient);
    }

    /* ---------- asynchronous (webhook) ---------- */

    @Test
    public void webhookAnswersImmediatelyAndRunsTheSearchAsync() throws Exception {
        address(body("12090-002", "http://203.0.113.10/hook"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.cep").value(nullValue()))
                .andExpect(jsonPath("$.logradouro").value(nullValue()));
        verify(asyncService).runAddressAsync("12090-002", "http://203.0.113.10/hook");
        verifyZeroInteractions(repository, addressClient);
    }

    @Test
    public void webhookOnAPrivateNetworkIsRefused() throws Exception {
        for (String webhook : new String[]{"http://127.0.0.1:8080/hook", "http://10.0.0.5/hook",
                "http://192.168.0.10/hook", "http://169.254.169.254/latest/meta-data"}) {
            legacyError(address(body("12090002", webhook)), 400, 130,
                    "Invalid webhook (only public http/https URLs are accepted)");
        }
        verifyZeroInteractions(asyncService, repository, addressClient);
    }

    @Test
    public void webhookMustBeAPlainHttpUrl() throws Exception {
        for (String webhook : new String[]{"ftp://203.0.113.10/hook", "file:///etc/passwd",
                "http://user:pass@203.0.113.10/hook", "not a url"}) {
            legacyError(address(body("12090002", webhook)), 400, 130,
                    "Invalid webhook (only public http/https URLs are accepted)");
        }
        verifyZeroInteractions(asyncService);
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
        mvc.perform(get(ADDRESS + "/arch-demo-status").header("Authorization", credential))
                .andExpect(status().isOk())
                .andExpect(content().string("alive"));
        mvc.perform(get(ADDRESS + "/arch-demo-status"))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
        verifyZeroInteractions(rulesRestTemplate);
    }
}
