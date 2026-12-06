package com.huntercodexs.cinegate.users.identity;

import com.huntercodexs.cinegate.users.database.model.UserEntity;
import com.huntercodexs.cinegate.users.domain.PublicId;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.huntercodexs.cinegate.users.account.AccountFixtures;
import com.huntercodexs.cinegate.users.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.users.database.model.PersonalDataAccessLogEntity;
import com.huntercodexs.cinegate.users.database.repository.PersonalDataAccessLogRepository;
import com.huntercodexs.cinegate.users.identity.controller.InternalUserController;
import com.huntercodexs.cinegate.users.identity.service.InvoiceIdentityService;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spec 016 (R3/R7): GET /internal/users/{id}/invoice-identity, the only answer of CINEGATE-USERS with the complete
 * CPF (for the invoice of an order), always recorded without the CPF.
 */
public class InvoiceIdentityFlowTest {

    private static final String PREFIX = "/huntercodexs/api/v1/cinegate";
    private static final String INTERNAL = PREFIX + "/internal/users";

    private AccountFixtures f;
    private final List<PersonalDataAccessLogEntity> accessLog = new ArrayList<>();
    private PersonalDataAccessLogRepository accessLogRepository;
    private MockMvc mvc;

    @Before
    public void setUp() {
        f = new AccountFixtures();
        accessLogRepository = mock(PersonalDataAccessLogRepository.class);
        when(accessLogRepository.save(any(PersonalDataAccessLogEntity.class))).thenAnswer(i -> {
            accessLog.add(i.getArgument(0));
            return i.getArgument(0);
        });
        InternalUserController controller = new InternalUserController(
                new InvoiceIdentityService(f.users, accessLogRepository, f.clock));
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .addPlaceholderValue("api.prefix", PREFIX)
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();
    }

    private ResultActions identity(Object userId, String orderId) throws Exception {
        return mvc.perform(orderId == null
                ? get(INTERNAL + "/" + userId + "/invoice-identity").header("Access-Code", "SYS-INTERNAL")
                : get(INTERNAL + "/" + userId + "/invoice-identity").param("orderId", orderId)
                .header("Access-Code", "SYS-INTERNAL"));
    }

    /*public id of the order (spec 025)*/
    private static final String ORDER = "77777777-7777-4777-8777-777777777777";

    private static ResultActions error(ResultActions result, int status, int code) throws Exception {
        return result.andExpect(status().is(status)).andExpect(jsonPath("$.errorCode").value(code));
    }

    @Test
    public void nameAndCompleteCpfForTheInvoiceAndTheAccessIsRecorded() throws Exception {
        UserEntity user = f.pendingUser("cliente@example.com", AccountFixtures.CPF);
        String userId = user.getPublicId();

        identity(userId, ORDER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cliente"))
                .andExpect(jsonPath("$.document").value("52998224725"));

        assertEquals(1, accessLog.size());
        PersonalDataAccessLogEntity entry = accessLog.get(0);
        assertEquals("SYS-INTERNAL", entry.getAccessCode());
        assertEquals("USER", entry.getSubjectType());
        assertEquals(user.getId(), entry.getSubjectId());
        assertEquals("INVOICE_BUYER", entry.getPurpose());
        assertEquals("order:" + ORDER, entry.getReference());
        assertEquals(AccountFixtures.NOW, entry.getAccessedAt());
        for (Object value : new Object[]{entry.getAccessCode(), entry.getReference(), entry.getPurpose()}) {
            assertFalse(String.valueOf(value).contains("52998224725"));
        }
    }

    @Test
    public void accountWithoutCpf() throws Exception {
        String operator = f.operatorUser("operador@example.com").getPublicId();
        error(identity(operator, ORDER), 422, 2011).andExpect(jsonPath("$.message").value("The account has no CPF"));
        assertTrue(accessLog.isEmpty());
    }

    @Test
    public void unknownUser() throws Exception {
        error(identity(PublicId.newId(), ORDER), 404, 2001);
        assertTrue(accessLog.isEmpty());
    }

    @Test
    public void orderIsRequired() throws Exception {
        String userId = f.pendingUser("cliente@example.com", AccountFixtures.CPF).getPublicId();
        error(identity(userId, null), 400, 2000);
        error(identity(userId, "0"), 400, 2000).andExpect(jsonPath("$.message", containsString("invalid orderId: 0")));
        error(identity(userId, "x"), 400, 2000);
        mvc.perform(get(INTERNAL + "/abc/invoice-identity").param("orderId", ORDER)).andExpect(status().isNotFound());
        verifyZeroInteractions(accessLogRepository);
    }
}
