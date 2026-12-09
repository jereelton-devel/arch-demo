package com.huntercodexs.cinegate.partnerintegration.event;

import com.huntercodexs.cinegate.partnerintegration.config.correlation.CorrelationId;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.config.router.RouterClient;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEventEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerEventRepository;
import com.huntercodexs.cinegate.partnerintegration.dto.ForwardedPartnerEventDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import javax.annotation.PreDestroy;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Delivers stored partner events to CINEGATE-ORDER (internal route, through CINEGATE-ROUTER with the internal service
 * account). Right after receiving (background) and again by {@link com.huntercodexs.cinegate.partnerintegration.job.PartnerEventForwardJob} while
 * PENDING. CINEGATE-ORDER deduplicates by eventId, so a repeated delivery is harmless.
 */
@Slf4j
@Component
public class PartnerEventForwarder {

    @Autowired
    RouterClient routerClient;

    @Autowired
    PartnerEventRepository repository;

    @Autowired
    PartnerRepository partners;

    @Autowired
    Clock clock;

    @Value("${order.partner-events-path}")
    String orderPath;

    @Value("${partner.events.max-forward-attempts:5}")
    int maxAttempts;

    ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "partner-event-forwarder");
        thread.setDaemon(true);
        return thread;
    });

    public void forwardAsync(Long id) {
        executor.execute(CorrelationId.propagate(() -> forward(id))); /*keeps the correlation id of the caller (spec 040)*/
    }

    /** Returns true when CINEGATE-ORDER accepted the event. */
    public boolean forward(Long id) {
        PartnerEventEntity event = repository.findById(id).orElse(null);
        if (event == null || !event.isPending()) {
            return false;
        }
        boolean delivered;
        try {
            /*CINEGATE-ORDER knows the partner by its public id (spec 025)*/
            PartnerEntity partner = partners.findById(event.getPartnerId())
                    .orElseThrow(() -> new IllegalStateException("partner " + event.getPartnerId() + " not found"));
            routerClient.exchangeInternal(HttpMethod.POST, orderPath, toOrder(event, partner.getPublicId()),
                    String.class);
            event.forwarded(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
            delivered = true;
            log.info("Partner event forwarded to CINEGATE-ORDER: " + event.getEventId());
        } catch (RestClientException | IllegalStateException e) {
            event.forwardFailed(maxAttempts);
            delivered = false;
            log.warn("Partner event " + event.getEventId() + " not forwarded (attempt " + event.getForwardAttempts()
                    + ", " + event.getStatus() + "): " + e.getMessage());
        }
        repository.save(event);
        return delivered;
    }

    static ForwardedPartnerEventDto toOrder(PartnerEventEntity event, String partnerPublicId) {
        ForwardedPartnerEventDto dto = new ForwardedPartnerEventDto();
        dto.setEventId(event.getEventId());
        dto.setPartnerId(partnerPublicId);
        dto.setType(event.getType().name());
        dto.setShowtimeId(event.getShowtimeId());
        dto.setReservationCode(event.getReservationCode());
        dto.setSeats(event.getSeats() == null ? null : event.seatList());
        dto.setOccurredAt(event.getOccurredAt());
        if (event.hasCharge()) {
            ForwardedPartnerEventDto.Charge charge = new ForwardedPartnerEventDto.Charge();
            charge.setChargeId(event.getChargeId());
            charge.setMethod(event.getChargeMethod() == null ? null : event.getChargeMethod().name());
            charge.setAmount(event.getChargeAmount());
            charge.setTransactionId(event.getTransactionId());
            charge.setPaidAt(event.getPaidAt());
            charge.setInvoiceNumber(event.getInvoiceNumber());
            dto.setCharge(charge);
        }
        return dto;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
