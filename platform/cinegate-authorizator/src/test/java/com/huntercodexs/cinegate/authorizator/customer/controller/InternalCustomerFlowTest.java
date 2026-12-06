package com.huntercodexs.cinegate.authorizator.customer.controller;

import com.huntercodexs.cinegate.authorizator.config.cinegate.AliveService;
import com.huntercodexs.cinegate.authorizator.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.authorizator.customer.model.CustomerCredentialEntity;
import com.huntercodexs.cinegate.authorizator.customer.repository.CustomerCredentialRepository;
import com.huntercodexs.cinegate.authorizator.customer.service.CustomerCredentialService;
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
    private MockMvc mvc;

    @Before
    public void setUp() {
        repository = mock(CustomerCredentialRepository.class);
        when(repository.save(any(CustomerCredentialEntity.class))).thenAnswer(i -> i.getArgument(0));
        CustomerCredentialService service = new CustomerCredentialService(repository, CLOCK, 5, 15);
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
}
