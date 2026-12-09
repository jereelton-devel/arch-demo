package com.huntercodexs.cinegate.users.controller;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.huntercodexs.cinegate.users.account.AccountFixtures;
import com.huntercodexs.cinegate.users.account.controller.AccountController;
import com.huntercodexs.cinegate.users.database.repository.PersonalDataAccessLogRepository;
import com.huntercodexs.cinegate.users.identity.controller.InternalUserController;
import com.huntercodexs.cinegate.users.identity.service.InvoiceIdentityService;
import com.huntercodexs.cinegate.users.config.cinegate.AliveController;
import com.huntercodexs.cinegate.users.config.cinegate.AliveService;
import com.huntercodexs.cinegate.users.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.users.database.model.UserEntity;
import com.huntercodexs.cinegate.users.service.UserService;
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
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spec 002 (R8 e R1): operator CRUD of /users with the real UserService over an in-memory user table (the same
 * fixtures of the /accounts flow) and the AUTHORIZATOR credential client mocked.
 */
public class UserFlowTest {

    private static final String PREFIX = "/huntercodexs/api/v1/cinegate";
    private static final String USERS = PREFIX + "/users";
    private static final String LOGIN = "cinegate:secret";
    private static final String MARIA = "{\"name\":\" Maria da Silva \",\"email\":\"Maria.Silva@Example.com\","
            + "\"phone\":\"12999998888\",\"birthDate\":\"1990-05-20\"}";

    private AccountFixtures f;
    private MockMvc mvc;

    @Before
    public void setUp() {
        f = new AccountFixtures();
        when(f.users.findAllByOrderByIdAsc()).thenAnswer(i -> {
            List<UserEntity> all = new ArrayList<>(f.userTable.values());
            all.sort(Comparator.comparing(UserEntity::getId));
            return all;
        });
        doAnswer(i -> f.userTable.remove(i.<UserEntity>getArgument(0).getId())).when(f.users).delete(any(UserEntity.class));

        UserService service = new UserService();
        ReflectionTestUtils.setField(service, "userRepository", f.users);
        ReflectionTestUtils.setField(service, "credentialClient", f.credentials);
        ReflectionTestUtils.setField(service, "accountTokenRepository", f.tokens);
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", service);

        AliveService aliveService = new AliveService();
        ReflectionTestUtils.setField(aliveService, "basicAuthService", LOGIN);
        AliveController alive = new AliveController();
        ReflectionTestUtils.setField(alive, "aliveService", aliveService);

        AccountController accounts = new AccountController(f.terms, f.service);
        InternalUserController internal = new InternalUserController(
                new InvoiceIdentityService(f.users, mock(PersonalDataAccessLogRepository.class), f.clock));

        mvc = MockMvcBuilders.standaloneSetup(controller, accounts,
                        new com.huntercodexs.cinegate.users.account.controller.AccountSecurityController(f.security),
                        internal, alive)
                .addPlaceholderValue("api.prefix", PREFIX)
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new StringHttpMessageConverter(), new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();
    }

    private ResultActions create(String json) throws Exception {
        return mvc.perform(post(USERS).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /*public id (spec 025) of the user stored with the internal id*/
    private String pid(long internalId) {
        return f.userTable.get(internalId).getPublicId();
    }

    private static final String SOME_ID = "00000000-0000-4000-8000-000000000001";

    private ResultActions update(String id, String json) throws Exception {
        return mvc.perform(put(USERS + "/" + id).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String user(String name, String email) {
        return "{\"name\":\"" + name + "\",\"email\":\"" + email + "\"}";
    }

    private static ResultActions error(ResultActions result, int status, int code) throws Exception {
        return result.andExpect(status().is(status)).andExpect(jsonPath("$.errorCode").value(code));
    }

    /* ---------- create ---------- */

    @Test
    public void createNormalizesAndAnswersTheActiveUser() throws Exception {
        create(MARIA)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(pid(101)))
                .andExpect(jsonPath("$.name").value("Maria da Silva"))
                .andExpect(jsonPath("$.email").value("maria.silva@example.com"))
                .andExpect(jsonPath("$.phone").value("12999998888"))
                .andExpect(jsonPath("$.birthDate").value("1990-05-20"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.createdAt").isString())
                .andExpect(jsonPath("$.createdAt", containsString("T")))
                .andExpect(jsonPath("$.document").doesNotExist());
        assertTrue(f.userTable.get(101L).getCreatedAt().getNano() == 0);
    }

    @Test
    public void createValidation() throws Exception {
        error(create("{}"), 400, 2000)
                .andExpect(jsonPath("$.message").value("Invalid data, please check the request [email, name]"));
        error(create(user("Maria", "not-an-email")), 400, 2000)
                .andExpect(jsonPath("$.message", containsString("[email]")));
        error(create("{\"name\":\"Maria\",\"email\":\"m@example.com\",\"phone\":\"12-9999\"}"), 400, 2000)
                .andExpect(jsonPath("$.message", containsString("[phone]")));
        error(create("{\"name\":\"Maria\",\"email\":\"m@example.com\",\"birthDate\":\"2999-01-01\"}"), 400, 2000)
                .andExpect(jsonPath("$.message", containsString("[birthDate]")));
        error(create("{\"name\":\"Maria\",\"email\":\"m@example.com\",\"birthDate\":\"20/05/1990\"}"), 400, 2000)
                .andExpect(jsonPath("$.message").value("Invalid data, please check the request"));
        error(create("not-json"), 400, 2000);
        /*current behavior: @Email runs before the normalization, so spaces around the email are refused*/
        error(create(user("Maria", " maria@example.com ")), 400, 2000)
                .andExpect(jsonPath("$.message", containsString("[email]")));
        assertTrue(f.userTable.isEmpty());
    }

    @Test
    public void emailAlreadyRegisteredIgnoringCaseAndSpaces() throws Exception {
        create(MARIA).andExpect(status().isCreated());
        error(create(user("Outra", "MARIA.SILVA@example.com")), 409, 2002)
                .andExpect(jsonPath("$.message").value("Email already registered"));
    }

    @Test
    public void concurrentCreateWithTheSameEmail() throws Exception {
        when(f.users.saveAndFlush(any(UserEntity.class))).thenThrow(new DataIntegrityViolationException("uk_users_email"));
        error(create(MARIA), 409, 2002);
    }

    /* ---------- read ---------- */

    @Test
    public void listAllInIdOrderOrFilterByEmail() throws Exception {
        create(MARIA).andExpect(status().isCreated());
        create(user("Joao", "joao@example.com")).andExpect(status().isCreated());

        mvc.perform(get(USERS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].email").value("maria.silva@example.com"))
                .andExpect(jsonPath("$[1].email").value("joao@example.com"));
        mvc.perform(get(USERS).param("email", " JOAO@example.com "))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(pid(102)));
        mvc.perform(get(USERS).param("email", "nobody@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get(USERS).param("email", ""))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    public void getOne() throws Exception {
        create(MARIA).andExpect(status().isCreated());
        mvc.perform(get(USERS + "/" + pid(101)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("maria.silva@example.com"));
        error(mvc.perform(get(USERS + "/" + SOME_ID)), 404, 2001).andExpect(jsonPath("$.message").value("User not found"));
    }

    @Test
    public void nonNumericIdIsNotARoute() throws Exception {
        mvc.perform(get(USERS + "/abc")).andExpect(status().isNotFound());
        /*spec 025: the internal AUTO_INCREMENT id is not a route id*/
        mvc.perform(get(USERS + "/101")).andExpect(status().isNotFound());
        mvc.perform(delete(USERS + "/abc")).andExpect(status().isNotFound());
        verify(f.users, never()).findByPublicId(anyString());
    }

    /* ---------- update ---------- */

    @Test
    public void updateReplacesTheData() throws Exception {
        create(MARIA).andExpect(status().isCreated());
        update(pid(101), "{\"name\":\"Maria Souza\",\"email\":\"maria.souza@example.com\",\"phone\":\"12988887777\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Maria Souza"))
                .andExpect(jsonPath("$.email").value("maria.souza@example.com"))
                .andExpect(jsonPath("$.phone").value("12988887777"))
                .andExpect(jsonPath("$.birthDate").doesNotExist());
    }

    @Test
    public void updateErrors() throws Exception {
        create(MARIA).andExpect(status().isCreated());
        create(user("Joao", "joao@example.com")).andExpect(status().isCreated());

        error(update(SOME_ID, user("X", "x@example.com")), 404, 2001);
        error(update(pid(102), user("Joao", "maria.silva@example.com")), 409, 2002);
        error(update(pid(101), "{\"name\":\"\"}"), 400, 2000);
        /*keeping its own email is not a conflict*/
        update(pid(101), user("Maria", "MARIA.SILVA@example.com")).andExpect(status().isOk());
    }

    @Test
    public void customerEmailCannotChangeThroughTheOperatorCrud() throws Exception {
        UserEntity customer = f.pendingUser("cliente@example.com", AccountFixtures.CPF);
        error(update(customer.getPublicId(), user("Cliente", "outro@example.com")), 422, 2010);
        update(customer.getPublicId(), user("Cliente Novo", "cliente@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cliente Novo"))
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"));
    }

    /*spec 016: the CPF of the customer only masked (CINEGATE-ORDER checks it before "CPF na nota")*/
    @Test
    public void customerCpfIsMaskedAndOperatorUserHasNone() throws Exception {
        UserEntity customer = f.pendingUser("cliente@example.com", AccountFixtures.CPF);
        mvc.perform(get(USERS + "/" + customer.getPublicId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.document").value("***.982.247-**"))
                .andExpect(content().string(not(containsString("52998224725"))));
        create(MARIA).andExpect(status().isCreated()).andExpect(jsonPath("$.document").doesNotExist());
        mvc.perform(get(USERS)).andExpect(content().string(not(containsString("52998224725"))));
    }

    /* ---------- delete ---------- */

    @Test
    public void deleteOperatorUserKeepsCredentialsUntouched() throws Exception {
        create(MARIA).andExpect(status().isCreated());
        String id = pid(101);
        mvc.perform(delete(USERS + "/" + id)).andExpect(status().isNoContent()).andExpect(content().string(""));
        assertFalse(f.userTable.containsKey(101L));
        verifyZeroInteractions(f.credentials);
        error(mvc.perform(delete(USERS + "/" + id)), 404, 2001);
    }

    @Test
    public void deleteCustomerAlsoRemovesTheCredential() throws Exception {
        UserEntity customer = f.pendingUser("cliente@example.com", AccountFixtures.CPF);
        mvc.perform(delete(USERS + "/" + customer.getPublicId())).andExpect(status().isNoContent());
        verify(f.credentials).delete(customer.getPublicId());
    }

    /* ---------- generic errors and status check ---------- */

    @Test
    public void unexpectedErrorIsUnknown() throws Exception {
        when(f.users.findByPublicId(anyString())).thenThrow(new IllegalStateException("Communications link failure"));
        error(mvc.perform(get(USERS + "/" + SOME_ID)), 500, 2099).andExpect(jsonPath("$.message").value("Unknown error"));
    }

    @Test
    public void methodNotAllowed() throws Exception {
        mvc.perform(patch(USERS + "/" + SOME_ID))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.errorCode").value(405));
    }

    @Test
    public void statusCheckOfEveryRoute() throws Exception {
        String credential = "Basic " + Base64.getEncoder().encodeToString(LOGIN.getBytes(StandardCharsets.UTF_8));
        for (String path : new String[]{"/users", "/users/" + SOME_ID, "/accounts/sign-up", "/accounts/me", "/accounts/me/terms",
                "/accounts/terms", "/internal/users/" + SOME_ID + "/invoice-identity"}) {
            mvc.perform(get(PREFIX + path + "/cinegate-status").header("Authorization", credential))
                    .andExpect(status().isOk())
                    .andExpect(content().string("alive"));
            mvc.perform(get(PREFIX + path + "/cinegate-status"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
        }
        verifyZeroInteractions(f.users);
    }
}
