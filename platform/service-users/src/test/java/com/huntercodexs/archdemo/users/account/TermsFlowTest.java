package com.huntercodexs.archdemo.users.account;

import com.huntercodexs.archdemo.users.account.controller.AccountController;
import com.huntercodexs.archdemo.users.account.service.TermsService;
import com.huntercodexs.archdemo.users.config.error.ApiExceptionHandler;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class TermsFlowTest {

    private static final String API = "/huntercodexs/arch-demo/service-users/api";

    private MockMvc mvc;

    @Before
    public void setUp() {
        AccountController controller = new AccountController(new TermsService("1.0"), new AccountFixtures().service);
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .addPlaceholderValue("api.prefix", API)
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    public void termsInForce() throws Exception {
        mvc.perform(get(API + "/accounts/terms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value("1.0"))
                .andExpect(jsonPath("$.content", containsString("Termos de uso")));
    }

    @Test
    public void acceptedVersionMustBeTheCurrentOne() {
        TermsService terms = new TermsService(" 1.0 ");
        assertEquals("1.0", terms.version());
        assertTrue(terms.isCurrent("1.0"));
        assertTrue(terms.isCurrent(" 1.0"));
        assertFalse(terms.isCurrent("0.9"));
        assertFalse(terms.isCurrent(null));
    }

    @Test
    public void missingTermsStopTheService() {
        for (String version : new String[]{"9.9", "../x", "", null}) {
            try {
                new TermsService(version);
                fail("accepted version " + version);
            } catch (IllegalStateException expected) {
                // ok
            }
        }
    }
}
