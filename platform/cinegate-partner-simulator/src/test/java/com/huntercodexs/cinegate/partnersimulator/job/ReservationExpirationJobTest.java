package com.huntercodexs.cinegate.partnersimulator.job;

import com.huntercodexs.cinegate.partnersimulator.service.ReservationService;
import org.junit.Test;

import java.util.Arrays;

import static org.mockito.Mockito.*;

public class ReservationExpirationJobTest {

    @Test
    public void oneFailureDoesNotStopTheOthers() {
        ReservationExpirationJob job = new ReservationExpirationJob();
        job.service = mock(ReservationService.class);
        when(job.service.dueReservationCodes()).thenReturn(Arrays.asList("r1", "r2", "r3"));
        when(job.service.expire("r1")).thenThrow(new IllegalStateException("boom"));
        when(job.service.expire("r2")).thenReturn(false);
        when(job.service.expire("r3")).thenReturn(true);

        job.run();

        verify(job.service).expire("r1");
        verify(job.service).expire("r2");
        verify(job.service).expire("r3");
    }
}
