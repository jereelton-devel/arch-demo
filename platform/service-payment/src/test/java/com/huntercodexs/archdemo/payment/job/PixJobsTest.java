package com.huntercodexs.archdemo.payment.job;

import com.huntercodexs.archdemo.payment.gateway.SimulatedPixSettler;
import com.huntercodexs.archdemo.payment.service.PaymentService;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;

import static org.mockito.Mockito.*;

public class PixJobsTest {

    @Test
    public void expirationJobSurvivesFailures() {
        PixExpirationJob job = new PixExpirationJob();
        job.service = mock(PaymentService.class);
        when(job.service.duePixIds()).thenReturn(Arrays.asList(1L, 2L));
        when(job.service.expirePix(1L)).thenThrow(new IllegalStateException("concurrent"));

        job.run();

        verify(job.service).expirePix(1L);
        verify(job.service).expirePix(2L);
    }

    @Test
    public void simulatedAcquirerPaysPixAfterTheConfiguredDelay() {
        SimulatedPixSettler settler = new SimulatedPixSettler();
        PaymentService service = mock(PaymentService.class);
        ReflectionTestUtils.setField(settler, "service", service);
        ReflectionTestUtils.setField(settler, "clock", Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC));
        ReflectionTestUtils.setField(settler, "settleSeconds", 5L);
        when(service.pendingPixIdsCreatedBefore(LocalDateTime.of(2026, 12, 3, 11, 59, 55)))
                .thenReturn(Arrays.asList(4L, 5L));
        when(service.settlePix(4L, true)).thenThrow(new IllegalStateException("already settled"));

        settler.run();

        verify(service).settlePix(4L, true);
        verify(service).settlePix(5L, true);
    }
}
