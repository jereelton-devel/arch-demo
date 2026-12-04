package com.huntercodexs.archdemo.payment.controller;

import com.huntercodexs.archdemo.payment.config.archdemo.AliveController;
import com.huntercodexs.archdemo.payment.config.archdemo.AliveService;
import com.huntercodexs.archdemo.payment.service.PaymentService;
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
 * Spec 002 (R1): the SERVICE-ROUTER calls GET {requested path}/arch-demo-status (basic auth = eureka.security.login)
 * before forwarding any request. With every controller of the service loaded, the status path of each route must
 * reach the AliveController (no route of the service may capture it) without touching the services.
 */
public class StatusCheckFlowTest {

    private static final String PREFIX = "/huntercodexs/arch-demo/service-payment/api";
    private static final String LOGIN = "arch-demo:secret";
    private static final String[] ROUTES = {
            "/payments",
            "/payments/1",
            "/payments/1/simulate-pix",
            "/internal/payments/1/refund"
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
            mvc.perform(get(PREFIX + route + "/arch-demo-status").header("Authorization", credential))
                    .andExpect(status().isOk())
                    .andExpect(content().string("alive"));
        }
        verifyZeroInteractions(paymentService);
    }

    /*Current behavior (spec 002, "Riscos e decisoes"): 200 with an empty body; the ROUTER only accepts "alive"*/
    @Test
    public void withoutOrWithAWrongCredentialIsNotAlive() throws Exception {
        String wrong = "Basic " + Base64.getEncoder().encodeToString("arch-demo:wrong".getBytes(StandardCharsets.UTF_8));
        for (String route : ROUTES) {
            mvc.perform(get(PREFIX + route + "/arch-demo-status"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
            mvc.perform(get(PREFIX + route + "/arch-demo-status").header("Authorization", wrong))
                    .andExpect(status().isOk())
                    .andExpect(content().string(""));
        }
        verifyZeroInteractions(paymentService);
    }
}
