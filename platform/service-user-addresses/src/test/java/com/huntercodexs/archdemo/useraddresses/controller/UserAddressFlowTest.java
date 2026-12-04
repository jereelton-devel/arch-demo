package com.huntercodexs.archdemo.useraddresses.controller;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.huntercodexs.archdemo.useraddresses.client.CepClient;
import com.huntercodexs.archdemo.useraddresses.client.UsersClient;
import com.huntercodexs.archdemo.useraddresses.config.archdemo.AliveController;
import com.huntercodexs.archdemo.useraddresses.config.archdemo.AliveService;
import com.huntercodexs.archdemo.useraddresses.config.error.ApiExceptionHandler;
import com.huntercodexs.archdemo.useraddresses.config.router.RouterClient;
import com.huntercodexs.archdemo.useraddresses.database.model.UserAddressEntity;
import com.huntercodexs.archdemo.useraddresses.database.repository.UserAddressRepository;
import com.huntercodexs.archdemo.useraddresses.dto.CepRequestDto;
import com.huntercodexs.archdemo.useraddresses.dto.CepResponseDto;
import com.huntercodexs.archdemo.useraddresses.service.UserAddressService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.*;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spec 002 (R9 e R1): /addresses with the real UserAddressService, UsersClient and CepClient over a mocked
 * RouterClient (SERVICE-USERS and SERVICE-POSTAL-CODE through the ROUTER) and an in-memory repository.
 */
public class UserAddressFlowTest {

    private static final String PREFIX = "/huntercodexs/arch-demo/service-user-addresses/api";
    private static final String ADDRESSES = PREFIX + "/addresses";
    private static final String USER_PATH = "/huntercodexs/arch-demo/service-users/api/users/{id}";
    private static final String CEP_PATH = "/huntercodexs/arch-demo/service-postal-code/api/address";
    private static final String LOGIN = "arch-demo:secret";
    private static final String BODY = "{\"userId\":42,\"postalCode\":\"12090-002\",\"number\":\" 100 \","
            + "\"complement\":\"Apto 12\"}";

    private final Map<Long, UserAddressEntity> table = new TreeMap<>();
    private RouterClient router;
    private UserAddressRepository repository;
    private MockMvc mvc;

    @Before
    public void setUp() {
        router = mock(RouterClient.class);
        repository = mock(UserAddressRepository.class);
        when(repository.save(any(UserAddressEntity.class))).thenAnswer(i -> {
            UserAddressEntity entity = i.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(table.size() + 1L);
            }
            table.put(entity.getId(), entity);
            return entity;
        });
        when(repository.findById(anyLong())).thenAnswer(i -> Optional.ofNullable(table.get(i.<Long>getArgument(0))));
        when(repository.findAllByOrderByIdAsc()).thenAnswer(i -> new ArrayList<>(table.values()));
        when(repository.findByUserIdOrderByIdAsc(anyLong())).thenAnswer(i -> {
            List<UserAddressEntity> found = new ArrayList<>();
            table.values().stream().filter(a -> a.getUserId().equals(i.getArgument(0))).forEach(found::add);
            return found;
        });
        doAnswer(i -> table.remove(i.<UserAddressEntity>getArgument(0).getId())).when(repository).delete(any());

        UsersClient usersClient = new UsersClient();
        ReflectionTestUtils.setField(usersClient, "routerClient", router);
        CepClient cepClient = new CepClient();
        ReflectionTestUtils.setField(cepClient, "routerClient", router);
        ReflectionTestUtils.setField(cepClient, "rulesCode", "XYZ12345");

        UserAddressService service = new UserAddressService();
        ReflectionTestUtils.setField(service, "repository", repository);
        ReflectionTestUtils.setField(service, "usersClient", usersClient);
        ReflectionTestUtils.setField(service, "cepClient", cepClient);
        UserAddressController controller = new UserAddressController();
        ReflectionTestUtils.setField(controller, "service", service);

        AliveService aliveService = new AliveService();
        ReflectionTestUtils.setField(aliveService, "basicAuthService", LOGIN);
        AliveController alive = new AliveController();
        ReflectionTestUtils.setField(alive, "aliveService", aliveService);

        mvc = MockMvcBuilders.standaloneSetup(controller, alive)
                .addPlaceholderValue("api.prefix", PREFIX)
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new StringHttpMessageConverter(), new MappingJackson2HttpMessageConverter(
                        Jackson2ObjectMapperBuilder.json().featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();

        userExists();
        cepFound();
    }

    private void userExists() {
        when(router.exchange(eq(HttpMethod.GET), eq(USER_PATH), isNull(), eq(String.class), any()))
                .thenReturn(ResponseEntity.ok("{\"id\":42}"));
    }

    private void usersFail(RuntimeException error) {
        when(router.exchange(eq(HttpMethod.GET), eq(USER_PATH), isNull(), eq(String.class), any())).thenThrow(error);
    }

    private void cepFound() {
        CepResponseDto cep = new CepResponseDto();
        cep.setCep("12090-002");
        cep.setLogradouro("Avenida Itália");
        cep.setBairro("Jardim das Nações");
        cep.setLocalidade("Taubaté");
        cep.setUf("SP");
        when(router.exchange(eq(HttpMethod.POST), eq(CEP_PATH), any(CepRequestDto.class), eq(CepResponseDto.class)))
                .thenReturn(ResponseEntity.ok(cep));
    }

    private void cepFails(RuntimeException error) {
        when(router.exchange(eq(HttpMethod.POST), eq(CEP_PATH), any(CepRequestDto.class), eq(CepResponseDto.class)))
                .thenThrow(error);
    }

    private static HttpClientErrorException clientError(HttpStatus status, String body) {
        return new HttpClientErrorException(status, status.getReasonPhrase(), body.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);
    }

    private ResultActions create(String json) throws Exception {
        return mvc.perform(post(ADDRESSES).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static ResultActions error(ResultActions result, int status, int code) throws Exception {
        return result.andExpect(status().is(status)).andExpect(jsonPath("$.errorCode").value(code));
    }

    private UserAddressEntity stored(long userId) {
        UserAddressEntity entity = new UserAddressEntity();
        entity.setUserId(userId);
        entity.setPostalCode("12090002");
        entity.setNumber("1");
        entity.setStreet("Rua");
        entity.setCreatedAt(LocalDateTime.of(2026, 12, 4, 10, 0));
        return repository.save(entity);
    }

    /* ---------- create ---------- */

    @Test
    public void createFillsTheAddressFromThePostalCode() throws Exception {
        create(BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.postalCode").value("12090002"))
                .andExpect(jsonPath("$.street").value("Avenida Itália"))
                .andExpect(jsonPath("$.number").value("100"))
                .andExpect(jsonPath("$.complement").value("Apto 12"))
                .andExpect(jsonPath("$.neighborhood").value("Jardim das Nações"))
                .andExpect(jsonPath("$.city").value("Taubaté"))
                .andExpect(jsonPath("$.state").value("SP"))
                .andExpect(jsonPath("$.createdAt").isString());

        verify(router).exchange(HttpMethod.GET, USER_PATH, null, String.class, 42L);
        ArgumentCaptor<CepRequestDto> cep = ArgumentCaptor.forClass(CepRequestDto.class);
        verify(router).exchange(eq(HttpMethod.POST), eq(CEP_PATH), cep.capture(), eq(CepResponseDto.class));
        assertEquals("XYZ12345", cep.getValue().getRulesCode());
        assertEquals("12090002", cep.getValue().getPostalCode());
        assertEquals("", cep.getValue().getWebhook());
        assertEquals(0, table.get(1L).getCreatedAt().getNano());
    }

    @Test
    public void createValidation() throws Exception {
        error(create("{}"), 400, 3000)
                .andExpect(jsonPath("$.message").value("Invalid data, please check the request [number, postalCode, userId]"));
        error(create("{\"userId\":42,\"postalCode\":\"abc\",\"number\":\"1\"}"), 400, 3000)
                .andExpect(jsonPath("$.message", containsString("[postalCode]")));
        error(create("{\"userId\":\"x\",\"postalCode\":\"12090002\",\"number\":\"1\"}"), 400, 3000);
        verifyZeroInteractions(router);
        assertTrue(table.isEmpty());
    }

    @Test
    public void unknownUserStopsBeforeThePostalCode() throws Exception {
        usersFail(clientError(HttpStatus.NOT_FOUND, "{\"errorCode\":2001,\"message\":\"User not found\"}"));
        error(create(BODY), 422, 3002).andExpect(jsonPath("$.message").value("User not found"));
        verify(router, never()).exchange(eq(HttpMethod.POST), anyString(), any(), any());
        assertTrue(table.isEmpty());
    }

    @Test
    public void routerOrUsersFailureIsABadGateway() throws Exception {
        /*a 404 from the ROUTER ({"code":50003}) is not "user not found"*/
        usersFail(clientError(HttpStatus.NOT_FOUND, "{\"code\":50003,\"message\":\"status service (not found)\"}"));
        error(create(BODY), 502, 3004);
        usersFail(clientError(HttpStatus.UNAUTHORIZED, "{\"code\":50002,\"message\":\"invalid access token\"}"));
        error(create(BODY), 502, 3004);
        usersFail(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR));
        error(create(BODY), 502, 3004);
        usersFail(new ResourceAccessException("Read timed out"));
        error(create(BODY), 502, 3004).andExpect(jsonPath("$.message").value("SERVICE-USERS request failed"));
        assertTrue(table.isEmpty());
    }

    @Test
    public void unknownPostalCode() throws Exception {
        cepFails(clientError(HttpStatus.NOT_FOUND, "{\"errorCode\":120,\"message\":\"Address not found\"}"));
        error(create(BODY), 422, 3003).andExpect(jsonPath("$.message").value("Postal code not found"));

        when(router.exchange(eq(HttpMethod.POST), eq(CEP_PATH), any(CepRequestDto.class), eq(CepResponseDto.class)))
                .thenReturn(ResponseEntity.ok(new CepResponseDto()));
        error(create(BODY), 422, 3003);
        assertTrue(table.isEmpty());
    }

    @Test
    public void postalCodeServiceFailureIsABadGateway() throws Exception {
        cepFails(clientError(HttpStatus.BAD_REQUEST, "{\"errorCode\":140,\"message\":\"Rules is not OK\"}"));
        error(create(BODY), 502, 3005);
        cepFails(clientError(HttpStatus.NOT_FOUND, "{\"code\":50003,\"message\":\"status service (not found)\"}"));
        error(create(BODY), 502, 3005);
        cepFails(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR));
        error(create(BODY), 502, 3005);
        cepFails(new ResourceAccessException("Connection refused"));
        error(create(BODY), 502, 3005)
                .andExpect(jsonPath("$.message").value("Postal code service (SERVICE-POSTAL-CODE) request failed"));
        assertTrue(table.isEmpty());
    }

    /* ---------- read and delete ---------- */

    @Test
    public void listAllOrByUser() throws Exception {
        stored(42);
        stored(7);
        stored(42);
        mvc.perform(get(ADDRESSES)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(3)));
        mvc.perform(get(ADDRESSES).param("userId", "42"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[1].id").value(3));
        mvc.perform(get(ADDRESSES).param("userId", "99")).andExpect(jsonPath("$", hasSize(0)));
        error(mvc.perform(get(ADDRESSES).param("userId", "abc")), 400, 3000);
    }

    @Test
    public void getOneAndNotFound() throws Exception {
        stored(42);
        mvc.perform(get(ADDRESSES + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.createdAt").value("2026-12-04T10:00:00"));
        error(mvc.perform(get(ADDRESSES + "/99")), 404, 3001).andExpect(jsonPath("$.message").value("Address not found"));
        mvc.perform(get(ADDRESSES + "/abc")).andExpect(status().isNotFound());
    }

    @Test
    public void delete() throws Exception {
        stored(42);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(ADDRESSES + "/1"))
                .andExpect(status().isNoContent());
        assertTrue(table.isEmpty());
        error(mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(ADDRESSES + "/1")),
                404, 3001);
        verifyZeroInteractions(router);
    }

    /* ---------- generic errors and status check ---------- */

    @Test
    public void unexpectedErrorIsUnknown() throws Exception {
        when(repository.findById(anyLong())).thenThrow(new IllegalStateException("Communications link failure"));
        error(mvc.perform(get(ADDRESSES + "/1")), 500, 3099).andExpect(jsonPath("$.message").value("Unknown error"));
    }

    @Test
    public void methodNotAllowed() throws Exception {
        error(mvc.perform(put(ADDRESSES + "/1")), 405, 405);
    }

    @Test
    public void statusCheck() throws Exception {
        String credential = "Basic " + Base64.getEncoder().encodeToString(LOGIN.getBytes(StandardCharsets.UTF_8));
        for (String path : new String[]{"/addresses", "/addresses/1"}) {
            mvc.perform(get(PREFIX + path + "/arch-demo-status").header("Authorization", credential))
                    .andExpect(status().isOk())
                    .andExpect(content().string("alive"));
            mvc.perform(get(PREFIX + path + "/arch-demo-status"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
        }
        verifyZeroInteractions(router, repository);
    }
}
