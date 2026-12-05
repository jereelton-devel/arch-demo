package com.huntercodexs.cinegate.users.account;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.huntercodexs.cinegate.users.account.controller.AccountController;
import com.huntercodexs.cinegate.users.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.users.database.model.UserEntity;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spec 016 (R10, D3): terms 1.1 in force; accounts of 1.0 only get a notice (termsUpdateAvailable) and may accept
 * the new version. Nothing is blocked.
 */
public class TermsAcceptanceFlowTest {

    private static final String PREFIX = "/huntercodexs/cinegate/service-users/api";
    private static final String ME = PREFIX + "/accounts/me";

    private AccountFixtures f;
    private MockMvc mvc;
    private UserEntity customer;

    @Before
    public void setUp() {
        f = new AccountFixtures("1.1");
        customer = f.pendingUser("cliente@example.com", AccountFixtures.CPF);
        mvc = MockMvcBuilders.standaloneSetup(new AccountController(f.terms, f.service))
                .addPlaceholderValue("api.prefix", PREFIX)
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();
    }

    private ResultActions accept(String customerId, String json) throws Exception {
        return mvc.perform(customerId == null
                ? post(ME + "/terms").contentType(MediaType.APPLICATION_JSON).content(json)
                : post(ME + "/terms").header("X-Customer-Id", customerId).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static ResultActions error(ResultActions result, int status, int code) throws Exception {
        return result.andExpect(status().is(status)).andExpect(jsonPath("$.errorCode").value(code));
    }

    @Test
    public void termsInForceAreTheNewVersion() throws Exception {
        mvc.perform(get(PREFIX + "/accounts/terms"))
                .andExpect(jsonPath("$.version").value("1.1"))
                .andExpect(jsonPath("$.content", containsString("CPF na nota")))
                .andExpect(jsonPath("$.content", containsString("CineGate")));
    }

    @Test
    public void oldAccountGetsANoticeAndAcceptsTheNewVersion() throws Exception {
        String id = String.valueOf(customer.getId());
        mvc.perform(get(ME).header("X-Customer-Id", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.termsVersion").value("1.0"))
                .andExpect(jsonPath("$.termsUpdateAvailable").value(true));

        f.clock.advanceSeconds(3600);
        accept(id, "{\"acceptedTermsVersion\":\" 1.1 \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.termsVersion").value("1.1"))
                .andExpect(jsonPath("$.termsUpdateAvailable").value(false))
                .andExpect(jsonPath("$.document").value("***.982.247-**"));
        assertEquals(AccountFixtures.NOW.plusHours(1), f.userTable.get(customer.getId()).getTermsAcceptedAt());

        /*accepting again changes nothing (keeps the date)*/
        f.clock.advanceSeconds(3600);
        accept(id, "{\"acceptedTermsVersion\":\"1.1\"}").andExpect(status().isOk());
        assertEquals(AccountFixtures.NOW.plusHours(1), f.userTable.get(customer.getId()).getTermsAcceptedAt());
        verify(f.users, times(1)).save(any(UserEntity.class));
    }

    @Test
    public void onlyTheVersionInForce() throws Exception {
        String id = String.valueOf(customer.getId());
        error(accept(id, "{\"acceptedTermsVersion\":\"1.0\"}"), 422, 2003);
        error(accept(id, "{\"acceptedTermsVersion\":\"2.0\"}"), 422, 2003);
        error(accept(id, "{}"), 400, 2000).andExpect(jsonPath("$.message", containsString("[acceptedTermsVersion]")));
        error(accept(id, "{\"acceptedTermsVersion\":\"123456789012345678901\"}"), 400, 2000);
        assertEquals("1.0", f.userTable.get(customer.getId()).getTermsVersion());
        verify(f.users, never()).save(any(UserEntity.class));
    }

    @Test
    public void loggedCustomerIsRequired() throws Exception {
        error(accept(null, "{\"acceptedTermsVersion\":\"1.1\"}"), 401, 2009);
        error(accept("999", "{\"acceptedTermsVersion\":\"1.1\"}"), 404, 2001);
    }

    @Test
    public void accountOfTheVersionInForceHasNoNotice() throws Exception {
        f.userTable.get(customer.getId()).acceptTerms("1.1", AccountFixtures.NOW);
        mvc.perform(get(ME).header("X-Customer-Id", String.valueOf(customer.getId())))
                .andExpect(jsonPath("$.termsUpdateAvailable").value(false));
    }
}
