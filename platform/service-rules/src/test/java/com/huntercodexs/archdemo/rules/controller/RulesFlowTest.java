package com.huntercodexs.archdemo.rules.controller;

import com.huntercodexs.archdemo.rules.config.archdemo.AliveController;
import com.huntercodexs.archdemo.rules.config.archdemo.AliveService;
import com.huntercodexs.archdemo.rules.database.model.RulesEntity;
import com.huntercodexs.archdemo.rules.database.model.RulesSettingsEntity;
import com.huntercodexs.archdemo.rules.database.repository.RulesRepository;
import com.huntercodexs.archdemo.rules.database.repository.RulesSettingsRepository;
import com.huntercodexs.archdemo.rules.service.RulesService;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spec 002 (R6 e R1): POST /check-rules (called by the SERVICE-POSTAL-CODE through the ROUTER) and its status check,
 * with the real RulesService and the repositories mocked. The contract is "status" (the POSTAL-CODE only reads it);
 * the messages are informative.
 */
public class RulesFlowTest {

    private static final String PREFIX = "/huntercodexs/arch-demo/service-rules/api";
    private static final String LOGIN = "arch-demo:secret";
    private static final String BODY = "{\"serviceId\":\"SERVICE-POSTAL-CODE\",\"rulesCode\":\"XYZ12345\"}";

    private RulesRepository rulesRepository;
    private RulesSettingsRepository settingsRepository;
    private MockMvc mvc;

    @Before
    public void setUp() {
        rulesRepository = mock(RulesRepository.class);
        settingsRepository = mock(RulesSettingsRepository.class);
        RulesService service = new RulesService();
        ReflectionTestUtils.setField(service, "rulesRepository", rulesRepository);
        ReflectionTestUtils.setField(service, "rulesSettingsRepository", settingsRepository);
        RulesController controller = new RulesController();
        ReflectionTestUtils.setField(controller, "rulesService", service);

        AliveService aliveService = new AliveService();
        ReflectionTestUtils.setField(aliveService, "basicAuthService", LOGIN);
        AliveController alive = new AliveController();
        ReflectionTestUtils.setField(alive, "aliveService", aliveService);

        mvc = MockMvcBuilders.standaloneSetup(controller, alive)
                .addPlaceholderValue("api.prefix", PREFIX)
                .build();
    }

    private static RulesEntity rule(int status) {
        return new RulesEntity(1L, "SERVICE-POSTAL-CODE", "XYZ12345", status, null, null);
    }

    private static RulesSettingsEntity settings(int status) {
        return new RulesSettingsEntity(1L, 1L, status, 1, "RULE-POSTAL-CODE-1", null, null, null);
    }

    private ResultActions checkRules(String body) throws Exception {
        return mvc.perform(post(PREFIX + "/check-rules").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    public void activeRuleAndSettingsAreOk() throws Exception {
        when(rulesRepository.findByServiceIdAndRulesCode("SERVICE-POSTAL-CODE", "XYZ12345")).thenReturn(rule(1));
        when(settingsRepository.findByRulesId(1L)).thenReturn(settings(1));
        checkRules(BODY)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Rules OK"));
    }

    @Test
    public void unknownOrInactiveRuleIsNok() throws Exception {
        checkRules(BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.message").value("Rules NOK"));
        verifyZeroInteractions(settingsRepository);

        /*the query only returns active rules; an inactive one that comes anyway is still refused*/
        when(rulesRepository.findByServiceIdAndRulesCode("SERVICE-POSTAL-CODE", "XYZ12345")).thenReturn(rule(0));
        checkRules(BODY)
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.message").value("Rules NOK"));
    }

    @Test
    public void missingOrInactiveSettingsIsNok() throws Exception {
        when(rulesRepository.findByServiceIdAndRulesCode("SERVICE-POSTAL-CODE", "XYZ12345")).thenReturn(rule(1));
        checkRules(BODY)
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.message").value("Rules NOK"));

        when(settingsRepository.findByRulesId(1L)).thenReturn(settings(0));
        checkRules(BODY)
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.message").value("Rules NOK"));
    }

    @Test
    public void databaseErrorIsAGenericException() throws Exception {
        when(rulesRepository.findByServiceIdAndRulesCode(any(), any()))
                .thenThrow(new IllegalStateException("Communications link failure to 10.0.0.5"));
        checkRules(BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.message").value("Rules Exception"));
    }

    /*Current behavior: missing fields go to the queries as null (no rule found -> NOK), no validation error*/
    @Test
    public void emptyRequestIsNok() throws Exception {
        checkRules("{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.message").value("Rules NOK"));
        verify(rulesRepository).findByServiceIdAndRulesCode(null, null);
        verify(settingsRepository, never()).findByRulesId(anyLong());
    }

    /*Current behavior: unreadable body is answered by Spring (400, empty body), without reaching the service*/
    @Test
    public void unreadableBodyIsBadRequest() throws Exception {
        checkRules("not-json")
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));
        verifyZeroInteractions(rulesRepository, settingsRepository);
    }

    @Test
    public void statusCheck() throws Exception {
        String credential = "Basic " + Base64.getEncoder().encodeToString(LOGIN.getBytes(StandardCharsets.UTF_8));
        mvc.perform(get(PREFIX + "/check-rules/arch-demo-status").header("Authorization", credential))
                .andExpect(status().isOk())
                .andExpect(content().string("alive"));
        mvc.perform(get(PREFIX + "/check-rules/arch-demo-status"))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
        String wrong = "Basic " + Base64.getEncoder().encodeToString("arch-demo:x".getBytes(StandardCharsets.UTF_8));
        mvc.perform(get(PREFIX + "/check-rules/arch-demo-status").header("Authorization", wrong))
                .andExpect(content().string(""));
    }
}
