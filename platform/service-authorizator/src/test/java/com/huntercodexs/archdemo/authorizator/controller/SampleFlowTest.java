package com.huntercodexs.archdemo.authorizator.controller;

import com.huntercodexs.archdemo.authorizator.config.archdemo.AliveController;
import com.huntercodexs.archdemo.authorizator.config.archdemo.AliveService;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spec 002 (R1/R4): GET /api/test and the service status checks of the AUTHORIZATOR (test, token and check_token),
 * called by the SERVICE-ROUTER with the basic auth of eureka.security.login.
 * The OAuth2 endpoints themselves are out of the flow tests (JdbcTokenStore; see the spec 002).
 */
public class SampleFlowTest {

    private static final String PREFIX = "/huntercodexs/arch-demo/service-authorizator/api";
    private static final String OAUTH = PREFIX + "/rest/oauth/v1/oauth";
    private static final String LOGIN = "arch-demo:secret";

    private MockMvc mvc;

    private static String basic(String credential) {
        return "Basic " + Base64.getEncoder().encodeToString(credential.getBytes(StandardCharsets.UTF_8));
    }

    @Before
    public void setUp() {
        AliveService aliveService = new AliveService();
        ReflectionTestUtils.setField(aliveService, "basicAuthService", LOGIN);
        SampleController sample = new SampleController();
        ReflectionTestUtils.setField(sample, "aliveService", aliveService);
        AliveController alive = new AliveController();
        ReflectionTestUtils.setField(alive, "aliveService", aliveService);
        mvc = MockMvcBuilders.standaloneSetup(sample, alive)
                .addPlaceholderValue("oauth.server.custom.endpoint", OAUTH)
                .build();
    }

    @Test
    public void testEndpoint() throws Exception {
        mvc.perform(get(PREFIX + "/test"))
                .andExpect(status().isOk())
                .andExpect(content().string("Test is running on SERVICE-AUTHORIZATOR from ARCH-DEMO"));
    }

    @Test
    public void statusChecksAnswerAliveWithTheEurekaCredential() throws Exception {
        for (String path : new String[]{PREFIX + "/test", OAUTH + "/token", OAUTH + "/check_token"}) {
            mvc.perform(get(path + "/arch-demo-status").header("Authorization", basic(LOGIN)))
                    .andExpect(status().isOk())
                    .andExpect(content().string("alive"));
        }
    }

    /*Current behavior (spec 002, "Riscos e decisoes"): 200 with an empty body; the ROUTER only accepts "alive"*/
    @Test
    public void statusChecksWithoutTheEurekaCredentialAreNotAlive() throws Exception {
        for (String path : new String[]{PREFIX + "/test", OAUTH + "/token", OAUTH + "/check_token"}) {
            mvc.perform(get(path + "/arch-demo-status"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
            mvc.perform(get(path + "/arch-demo-status").header("Authorization", basic("arch-demo:wrong")))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
            mvc.perform(get(path + "/arch-demo-status").header("Authorization", "Basic %%%not-base64"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
        }
    }
}
