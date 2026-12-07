package com.huntercodexs.cinegate.partnersimulator.demo;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import org.junit.Test;
import org.springframework.http.HttpStatus;

import static org.junit.Assert.*;

public class FaultTest {

    @Test
    public void operationOfARequest() {
        assertEquals(FaultOperation.SHOWTIMES, FaultOperation.of("GET", "/showtimes"));
        assertEquals(FaultOperation.SHOWTIME, FaultOperation.of("GET", "/showtimes/12"));
        assertEquals(FaultOperation.RESERVE, FaultOperation.of("POST", "/reservations"));
        assertEquals(FaultOperation.CONFIRM, FaultOperation.of("POST", "/reservations/ab-12/confirm"));
        assertEquals(FaultOperation.RELEASE, FaultOperation.of("POST", "/reservations/ab-12/release"));
        assertNull(FaultOperation.of("POST", "/reservations/ab-12/box-office-release"));
        assertNull(FaultOperation.of("POST", "/showtimes/12/cancel"));
        assertNull(FaultOperation.of("GET", "/demo/faults"));
        assertNull(FaultOperation.of("GET", "/reservations"));
    }

    @Test
    public void rejectionOfEachOperation() {
        assertEquals(ApiError.SEAT_UNAVAILABLE, FaultOperation.RESERVE.rejection());
        assertEquals(ApiError.RESERVATION_EXPIRED, FaultOperation.CONFIRM.rejection());
        assertEquals(ApiError.INVALID_RESERVATION_STATE, FaultOperation.RELEASE.rejection());
    }

    @Test
    public void errorDefaultsTo500() {
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                Fault.of(FaultOperation.RESERVE, FaultMode.ERROR, null, null, null).status());
    }

    @Test(expected = IllegalArgumentException.class)
    public void delayNeedsDelayMs() {
        Fault.of(FaultOperation.RESERVE, FaultMode.DELAY, null, null, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void delayIsLimited() {
        Fault.of(FaultOperation.RESERVE, FaultMode.DELAY, 60_001L, null, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void statusMustBeAnError() {
        Fault.of(FaultOperation.RESERVE, FaultMode.ERROR, null, 302, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void unknownStatusIsRejected() {
        Fault.of(FaultOperation.RESERVE, FaultMode.ERROR, null, 999, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void timesMustBePositive() {
        Fault.of(FaultOperation.RESERVE, FaultMode.ERROR, null, null, 0);
    }

    @Test
    public void registryUsesTheTimesAndForgetsExhaustedFaults() {
        FaultRegistry registry = new FaultRegistry();
        registry.put(Fault.of(FaultOperation.CONFIRM, FaultMode.REJECT, null, null, 2));

        assertTrue(registry.take(FaultOperation.CONFIRM).isPresent());
        assertEquals(Integer.valueOf(1), registry.list().get(0).remaining());
        assertTrue(registry.take(FaultOperation.CONFIRM).isPresent());
        assertTrue(registry.list().isEmpty());
        assertFalse(registry.take(FaultOperation.CONFIRM).isPresent());
        assertFalse(registry.take(FaultOperation.RESERVE).isPresent());
    }

    @Test
    public void unlimitedFaultStaysUntilCleared() {
        FaultRegistry registry = new FaultRegistry();
        registry.put(Fault.of(FaultOperation.RESERVE, FaultMode.ERROR, null, 503, null));
        for (int i = 0; i < 5; i++) {
            assertTrue(registry.take(FaultOperation.RESERVE).isPresent());
        }
        assertNull(registry.list().get(0).remaining());
        registry.clear(FaultOperation.RESERVE);
        assertFalse(registry.take(FaultOperation.RESERVE).isPresent());
    }

    @Test
    public void newFaultReplacesThePreviousOfTheOperation() {
        FaultRegistry registry = new FaultRegistry();
        registry.put(Fault.of(FaultOperation.RESERVE, FaultMode.ERROR, null, null, null));
        registry.put(Fault.of(FaultOperation.RESERVE, FaultMode.REJECT, null, null, null));
        assertEquals(1, registry.list().size());
        assertEquals(FaultMode.REJECT, registry.take(FaultOperation.RESERVE).get().mode());
    }

    @Test
    public void backOfficeScreenNeitherFailsNorConsumesThePlatformFault() throws Exception {
        FaultRegistry registry = new FaultRegistry();
        registry.put(Fault.of(FaultOperation.SHOWTIMES, FaultMode.ERROR, null, null, 1));
        FaultInterceptor interceptor = new FaultInterceptor(registry, "/api");

        org.springframework.mock.web.MockHttpServletRequest screen =
                new org.springframework.mock.web.MockHttpServletRequest("GET", "/api/showtimes");
        screen.addHeader(FaultInterceptor.BACK_OFFICE_HEADER, "true");
        assertTrue(interceptor.preHandle(screen, new org.springframework.mock.web.MockHttpServletResponse(), null));
        /*the fault is still there for the platform call*/
        assertEquals(1, registry.list().size());
        assertTrue(registry.take(FaultOperation.SHOWTIMES).isPresent());
    }

    @Test
    public void holdTimeDefaultsToTheConfiguredMinutes() {
        DemoSettings settings = new DemoSettings(10);
        assertEquals(600, settings.hold().getSeconds());
        settings.holdSeconds(5L);
        assertEquals(5, settings.hold().getSeconds());
        settings.holdSeconds(null);
        assertEquals(600, settings.hold().getSeconds());
    }

    @Test(expected = IllegalArgumentException.class)
    public void holdSecondsIsLimited() {
        new DemoSettings(10).holdSeconds(3601L);
    }
}
