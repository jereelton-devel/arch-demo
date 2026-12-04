package com.huntercodexs.archdemo.order.controller;

import com.huntercodexs.archdemo.order.config.archdemo.AliveController;
import com.huntercodexs.archdemo.order.config.archdemo.AliveService;
import com.huntercodexs.archdemo.order.service.OrderEventService;
import com.huntercodexs.archdemo.order.service.OrderService;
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

    private static final String PREFIX = "/huntercodexs/arch-demo/service-order/api";
    private static final String LOGIN = "arch-demo:secret";
    private static final String[] ROUTES = {
            "/orders",
            "/orders/1",
            "/orders/1/tickets",
            "/orders/1/confirm",
            "/orders/1/pay",
            "/orders/1/cancel",
            "/internal/orders/1/payment-events",
            "/internal/partner-events"
    };

    private OrderService orderService;
    private OrderEventService orderEventService;

    private MockMvc mvc;

    @Before
    public void setUp() {
        orderService = mock(OrderService.class);
        OrderController orderController = new OrderController();
        ReflectionTestUtils.setField(orderController, "service", orderService);
        orderEventService = mock(OrderEventService.class);
        InternalOrderController internalOrderController = new InternalOrderController();
        ReflectionTestUtils.setField(internalOrderController, "service", orderEventService);

        AliveService aliveService = new AliveService();
        ReflectionTestUtils.setField(aliveService, "basicAuthService", LOGIN);
        AliveController alive = new AliveController();
        ReflectionTestUtils.setField(alive, "aliveService", aliveService);

        mvc = MockMvcBuilders.standaloneSetup(orderController, internalOrderController, alive)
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
        verifyZeroInteractions(orderService, orderEventService);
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
        verifyZeroInteractions(orderService, orderEventService);
    }
}
