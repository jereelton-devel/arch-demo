package com.huntercodexs.cinegate.order.controller;

import com.huntercodexs.cinegate.order.config.cinegate.AliveController;
import com.huntercodexs.cinegate.order.config.cinegate.AliveService;
import com.huntercodexs.cinegate.order.service.OrderEventService;
import com.huntercodexs.cinegate.order.service.OrderService;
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
            "/orders",
            "/orders/00000000-0000-4000-8000-000000000001",
            "/orders/00000000-0000-4000-8000-000000000001/tickets",
            "/orders/00000000-0000-4000-8000-000000000001/confirm",
            "/orders/00000000-0000-4000-8000-000000000001/pay",
            "/orders/00000000-0000-4000-8000-000000000001/cancel",
            "/internal/orders/00000000-0000-4000-8000-000000000001/payment-events",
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
            mvc.perform(get(PREFIX + route + "/cinegate-status").header("Authorization", credential))
                    .andExpect(status().isOk())
                    .andExpect(content().string("alive"));
        }
        verifyZeroInteractions(orderService, orderEventService);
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
        verifyZeroInteractions(orderService, orderEventService);
    }
}
