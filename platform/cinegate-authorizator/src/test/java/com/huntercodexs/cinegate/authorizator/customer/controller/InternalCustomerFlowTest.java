package com.huntercodexs.cinegate.authorizator.customer.controller;

import com.huntercodexs.cinegate.authorizator.config.cinegate.AliveService;
import com.huntercodexs.cinegate.authorizator.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.authorizator.customer.model.CustomerCredentialEntity;
import com.huntercodexs.cinegate.authorizator.customer.repository.CustomerCredentialRepository;
import com.huntercodexs.cinegate.authorizator.customer.service.CustomerCredentialService;
import com.huntercodexs.cinegate.authorizator.customer.service.CustomerSessionRevoker;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static com.huntercodexs.cinegate.authorizator.customer.CustomerFixtures.CLOCK;
import static com.huntercodexs.cinegate.authorizator.customer.CustomerFixtures.pending;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class InternalCustomerFlowTest {

    private static final String PREFIX = "/huntercodexs/api/v1/cinegate";

    private CustomerCredentialRepository repository;
    private CustomerSessionRevoker sessions;
    private MockMvc mvc;

    @Before
    public void setUp() {
        repository = mock(CustomerCredentialRepository.class);
        sessions = mock(CustomerSessionRevoker.class);
        when(repository.saveAndFlush(any(CustomerCredentialEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(repository.save(any(CustomerCredentialEntity.class))).thenAnswer(i -> i.getArgument(0));
        CustomerCredentialService service = new CustomerCredentialService(repository, sessions, CLOCK, 5, 15);
        mvc = MockMvcBuilders.standaloneSetup(new InternalCustomerController(service, mock(AliveService.class)))
                .setControllerAdvice(new ApiExceptionHandler())
                .addPlaceholderValue("api.prefix", PREFIX)
                .build();
    }

    private static String body(String password) {
        return "{\"userId\":\"00000000-0000-4000-8000-000000000042\",\"email\":\"maria@example.com\",\"password\":\"" + password + "\"}";
    }

    @Test
    public void createPendingCredentialWithoutReturningThePassword() throws Exception {
        mvc.perform(post(PREFIX + "/internal/customers").contentType(MediaType.APPLICATION_JSON).content(body("secret123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value("00000000-0000-4000-8000-000000000042"))
                .andExpect(jsonPath("$.email").value("maria@example.com"))
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    public void weakPasswordIsRejected() throws Exception {
        mvc.perform(post(PREFIX + "/internal/customers").contentType(MediaType.APPLICATION_JSON).content(body("onlyletters")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(10000))
                .andExpect(jsonPath("$.message").value(containsString("password")));
        mvc.perform(post(PREFIX + "/internal/customers").contentType(MediaType.APPLICATION_JSON).content(body("abc123")))
                .andExpect(jsonPath("$.errorCode").value(10000));
    }

    @Test
    public void duplicatedCredential() throws Exception {
        when(repository.existsByUserIdOrEmail("00000000-0000-4000-8000-000000000042", "maria@example.com")).thenReturn(true);
        mvc.perform(post(PREFIX + "/internal/customers").contentType(MediaType.APPLICATION_JSON).content(body("secret123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(10001));
    }

    @Test
    public void activate() throws Exception {
        when(repository.findByUserId("00000000-0000-4000-8000-000000000042")).thenReturn(Optional.of(pending("00000000-0000-4000-8000-000000000042", "maria@example.com")));
        mvc.perform(post(PREFIX + "/internal/customers/00000000-0000-4000-8000-000000000042/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    public void activateUnknown() throws Exception {
        mvc.perform(post(PREFIX + "/internal/customers/00000000-0000-4000-8000-000000000042/activate"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(10002));
    }

    @Test
    public void deleteIsAlwaysNoContent() throws Exception {
        mvc.perform(delete(PREFIX + "/internal/customers/00000000-0000-4000-8000-000000000042")).andExpect(status().isNoContent());
    }

    /* ---------- spec 017 ---------- */

    private static final String CUSTOMER = PREFIX + "/internal/customers/00000000-0000-4000-8000-000000000042";

    private org.springframework.test.web.servlet.ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                                                                     String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    public void changePasswordRevokesTheSessions() throws Exception {
        when(repository.findByUserId("00000000-0000-4000-8000-000000000042"))
                .thenReturn(Optional.of(com.huntercodexs.cinegate.authorizator.customer.CustomerFixtures.active("00000000-0000-4000-8000-000000000042", "maria@example.com")));
        json(put(CUSTOMER + "/password"), "{\"password\":\"newSecret456\"}").andExpect(status().isNoContent());
        verify(sessions).revokeAll("customer:00000000-0000-4000-8000-000000000042");
        json(put(CUSTOMER + "/password"), "{\"password\":\"weak\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(10000));
    }

    @Test
    public void checkPassword() throws Exception {
        when(repository.findByUserId("00000000-0000-4000-8000-000000000042"))
                .thenReturn(Optional.of(com.huntercodexs.cinegate.authorizator.customer.CustomerFixtures.active("00000000-0000-4000-8000-000000000042", "maria@example.com")));
        json(post(CUSTOMER + "/password/check"), "{\"password\":\"secret123\"}").andExpect(status().isNoContent());
        json(post(CUSTOMER + "/password/check"), "{\"password\":\"wrong\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(10003));
    }

    @Test
    public void lockedCredentialOnCheck() throws Exception {
        CustomerCredentialEntity entity = com.huntercodexs.cinegate.authorizator.customer.CustomerFixtures.active("00000000-0000-4000-8000-000000000042", "maria@example.com");
        entity.registerFailure(com.huntercodexs.cinegate.authorizator.customer.CustomerFixtures.now(), 1, 15);
        when(repository.findByUserId("00000000-0000-4000-8000-000000000042")).thenReturn(Optional.of(entity));
        json(post(CUSTOMER + "/password/check"), "{\"password\":\"secret123\"}")
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.errorCode").value(10004));
    }

    @Test
    public void changeEmail() throws Exception {
        when(repository.findByUserId("00000000-0000-4000-8000-000000000042"))
                .thenReturn(Optional.of(com.huntercodexs.cinegate.authorizator.customer.CustomerFixtures.active("00000000-0000-4000-8000-000000000042", "maria@example.com")));
        json(put(CUSTOMER + "/email"), "{\"email\":\"maria.nova@example.com\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("00000000-0000-4000-8000-000000000042"))
                .andExpect(jsonPath("$.email").value("maria.nova@example.com"));
        json(put(CUSTOMER + "/email"), "{\"email\":\"not-an-email\"}")
                .andExpect(jsonPath("$.errorCode").value(10000));
        verifyZeroInteractions(sessions);
    }

    @Test
    public void changeEmailOfUnknownUser() throws Exception {
        json(put(CUSTOMER + "/email"), "{\"email\":\"maria.nova@example.com\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(10002));
    }
}
