package com.huntercodexs.cinegate.partnersimulator.config.tenant;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.config.security.ApiKeyInterceptor;
import org.junit.After;
import org.junit.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.Assert.*;

public class TenantsTest {

    private final Tenants tenants = TenantTesting.tenants();

    @After
    public void tearDown() {
        TenantContext.clear();
    }

    @Test
    public void theApiKeyTellsTheCinema() {
        assertEquals("CINE-CENTRO", tenants.byApiKey("centro-key").get().getCode());
        assertEquals("CINE-DEMO", tenants.byApiKey("demo-key").get().getCode());
        assertFalse(tenants.byApiKey("other").isPresent());
        assertFalse(tenants.byApiKey(null).isPresent());
    }

    @Test
    public void unknownCodeBelongsToTheMainCinema() {
        assertEquals("CINE-DEMO", tenants.byCodeOrMain("NOPE").getCode());
        assertEquals("CINE-DEMO", tenants.currentCode());
        TenantTesting.as(TenantTesting.CENTRO, () -> assertEquals("CINE-CENTRO", tenants.currentCode()));
    }

    @Test
    public void withoutARequestEverythingIsAllowed() {
        assertTrue(TenantContext.allows("CINE-CENTRO"));
        TenantTesting.as(TenantTesting.DEMO, () -> {
            assertTrue(TenantContext.allows("CINE-DEMO"));
            assertFalse(TenantContext.allows("CINE-CENTRO"));
        });
    }

    @Test
    public void extraCinemasComeFromTheProperties() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("partner.extra-tenants[0].code", "CINE-CENTRO")
                .withProperty("partner.extra-tenants[0].name", "Cine Demo Centro")
                .withProperty("partner.extra-tenants[0].api-key", "centro-key")
                .withProperty("partner.extra-tenants[0].access-code", "PTN-CINE-CENTRO")
                .withProperty("partner.extra-tenants[0].city", "Rio de Janeiro")
                .withProperty("partner.extra-tenants[0].state", "RJ");
        Tenants fromProperties = new Tenants(environment, "CINE-DEMO", "Cine Demo", "demo-key", "c", "s", "PTN-CINE-DEMO",
                "w", "Bela Vista", "S\u00e3o Paulo", "SP");
        assertEquals(2, fromProperties.all().size());
        /*where each cinema is, shown in the back-office*/
        assertEquals("S\u00e3o Paulo", fromProperties.main().getCity());
        assertEquals("Bela Vista", fromProperties.main().getDistrict());
        assertEquals("RJ", fromProperties.byCode("CINE-CENTRO").get().getState());
        assertNull(fromProperties.byCode("CINE-CENTRO").get().getDistrict());
        assertEquals("PTN-CINE-CENTRO", fromProperties.byApiKey("centro-key").get().getAccessCode());
        assertEquals("Tenant[CINE-CENTRO]", fromProperties.byCode("CINE-CENTRO").get().toString());
    }

    @Test
    public void theInterceptorSetsAndClearsTheCinemaOfTheRequest() {
        ApiKeyInterceptor interceptor = new ApiKeyInterceptor(tenants);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Api-Key", "centro-key");
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), null));
        assertEquals("CINE-CENTRO", TenantContext.code());
        interceptor.afterCompletion(request, new MockHttpServletResponse(), null, null);
        assertNull(TenantContext.code());
    }

    @Test(expected = ApiException.class)
    public void anUnknownKeyIsRejected() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Api-Key", "wrong");
        new ApiKeyInterceptor(tenants).preHandle(request, new MockHttpServletResponse(), null);
    }
}
