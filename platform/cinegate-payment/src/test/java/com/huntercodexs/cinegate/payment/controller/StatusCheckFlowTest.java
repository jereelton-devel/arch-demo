package com.huntercodexs.cinegate.payment.controller;

import com.huntercodexs.cinegate.payment.config.cinegate.AliveController;
import com.huntercodexs.cinegate.payment.config.cinegate.AliveService;
import com.huntercodexs.cinegate.payment.service.PaymentService;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyZeroInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spec 002 (R1): the CINEGATE-ROUTER calls GET {requested path}/cinegate-status (basic auth = eureka.security.login)
 * before forwarding any request. With every controller of the service loaded, the status path of each route must
 * reach the AliveController (no route of the service may capture it) without touching the services.
 */
public class StatusCheckFlowTest {

    private static final String PREFIX = "/huntercodexs/api/v1/cinegate";
    private static final String LOGIN = "cinegate:secret";
    private static final String[] ROUTES = {
            "/payments",
            "/payments/00000000-0000-4000-8000-000000000001",
            "/payments/00000000-0000-4000-8000-000000000001/simulate-pix",
            "/internal/payments/00000000-0000-4000-8000-000000000001/refund"
    };

    private PaymentService paymentService;

    private MockMvc mvc;

    @Before
    public void setUp() {
        paymentService = mock(PaymentService.class);
        PaymentController paymentController = new PaymentController();
        ReflectionTestUtils.setField(paymentController, "service", paymentService);
        InternalPaymentController internalPaymentController = new InternalPaymentController();
        ReflectionTestUtils.setField(internalPaymentController, "service", paymentService);

        AliveService aliveService = new AliveService();
        ReflectionTestUtils.setField(aliveService, "basicAuthService", LOGIN);
        AliveController alive = new AliveController();
        ReflectionTestUtils.setField(alive, "aliveService", aliveService);

        mvc = MockMvcBuilders.standaloneSetup(paymentController, internalPaymentController, alive)
                .addPlaceholderValue("api.prefix", PREFIX)
                .build();
    }

    @Test
    public void everyRouteAnswersAliveWithTheEurekaCredential() throws Exception {
        String credential = "Basic " + Base64.getEncoder().encodeToString(LOGIN.getBytes(StandardCharsets.UTF_8));
        for (String route : ROUTES) {
            mvc.perform(get(PREFIX + route + "/cinegate-status").header("Authorization", credential))
                    .andExpect(status().isOk())
                    .andExpect(content().string("alive"));
        }
        verifyZeroInteractions(paymentService);
    }

    /*Current behavior (spec 002, "Riscos e decisoes"): 200 with an empty body; the ROUTER only accepts "alive"*/
    @Test
    public void withoutOrWithAWrongCredentialIsNotAlive() throws Exception {
        String wrong = "Basic " + Base64.getEncoder().encodeToString("cinegate:wrong".getBytes(StandardCharsets.UTF_8));
        for (String route : ROUTES) {
            mvc.perform(get(PREFIX + route + "/cinegate-status"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
            mvc.perform(get(PREFIX + route + "/cinegate-status").header("Authorization", wrong))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
        }
        verifyZeroInteractions(paymentService);
    }
}
