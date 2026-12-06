package com.huntercodexs.cinegate.partnerintegration.controller;

import com.huntercodexs.cinegate.partnerintegration.config.cinegate.AliveController;
import com.huntercodexs.cinegate.partnerintegration.config.cinegate.AliveService;
import com.huntercodexs.cinegate.partnerintegration.invoice.PartnerInvoiceService;
import com.huntercodexs.cinegate.partnerintegration.service.PartnerEventService;
import com.huntercodexs.cinegate.partnerintegration.service.PartnerService;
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
            "/partners",
            "/partners/me",
            "/partners/00000000-0000-4000-8000-000000000001",
            "/partners/00000000-0000-4000-8000-000000000001/showtimes",
            "/partners/00000000-0000-4000-8000-000000000001/showtimes/SHOW-1",
            "/partners/00000000-0000-4000-8000-000000000001/reservations",
            "/partners/00000000-0000-4000-8000-000000000001/reservations/abc-123/confirm",
            "/partners/00000000-0000-4000-8000-000000000001/reservations/abc-123/release",
            "/partners/events",
            "/partners/me/invoices",
            "/partners/me/invoices/00000000-0000-4000-8000-000000000001"
    };

    private PartnerService partnerService;
    private PartnerEventService partnerEventService;
    private PartnerInvoiceService partnerInvoiceService;

    private MockMvc mvc;

    @Before
    public void setUp() {
        partnerService = mock(PartnerService.class);
        PartnerController partnerController = new PartnerController();
        ReflectionTestUtils.setField(partnerController, "service", partnerService);
        partnerEventService = mock(PartnerEventService.class);
        PartnerEventController partnerEventController = new PartnerEventController();
        ReflectionTestUtils.setField(partnerEventController, "service", partnerEventService);

        AliveService aliveService = new AliveService();
        ReflectionTestUtils.setField(aliveService, "basicAuthService", LOGIN);
        AliveController alive = new AliveController();
        ReflectionTestUtils.setField(alive, "aliveService", aliveService);

        partnerInvoiceService = mock(PartnerInvoiceService.class);
        PartnerInvoiceController partnerInvoiceController = new PartnerInvoiceController(partnerInvoiceService);

        mvc = MockMvcBuilders.standaloneSetup(partnerController, partnerEventController, partnerInvoiceController, alive)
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
        verifyZeroInteractions(partnerService, partnerEventService, partnerInvoiceService);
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
        verifyZeroInteractions(partnerService, partnerEventService, partnerInvoiceService);
    }
}
