package com.huntercodexs.cinegate.payment.event;

import com.huntercodexs.cinegate.payment.config.correlation.CorrelationId;
import com.huntercodexs.cinegate.payment.config.router.RouterClient;
import com.huntercodexs.cinegate.payment.database.repository.PaymentRepository;
import com.huntercodexs.cinegate.payment.dto.PaymentEventDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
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
 * Tells CINEGATE-ORDER the settlement of a PIX (APPROVED, REFUSED or EXPIRED), in the background, through
 * CINEGATE-ROUTER with the internal service account (route /internal/). Up to maxAttempts tries with linear backoff;
 * a lost notification is recovered by the reconciliation of CINEGATE-ORDER (spec 003, phase 6), which reads the
 * payment. CINEGATE-ORDER must accept a repeated notification.
 */
@Slf4j
@Component
public class OrderNotifier {

    @Autowired
    RouterClient routerClient;

    @Autowired
    PaymentRepository repository;

    @Autowired
    Clock clock;

    @Value("${order.payment-events-path}")
    String path;

    @Value("${payment.order-callback.max-attempts:3}")
    int maxAttempts;

    @Value("${payment.order-callback.backoff-ms:1000}")
    long backoffMs;

    ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "order-notifier");
        thread.setDaemon(true);
        return thread;
    });

    public void notifyAsync(PaymentEventDto event) {
        executor.execute(CorrelationId.propagate(() -> notifyOrder(event))); /*keeps the correlation id of the caller (spec 040)*/
    }

    /** Returns true when CINEGATE-ORDER accepted the event. */
    public boolean notifyOrder(PaymentEventDto event) {
        for (int attempt = 1; attempt <= Math.max(1, maxAttempts); attempt++) {
            try {
                routerClient.exchangeInternal(HttpMethod.POST, path, event, String.class, event.getOrderId());
                log.info("Payment " + event.getPaymentId() + " " + event.getStatus() + " notified to order "
                        + event.getOrderId() + " (attempt " + attempt + ")");
                markNotified(event.getPaymentId());
                return true;
            } catch (RestClientException | IllegalStateException e) {
                log.warn("Payment " + event.getPaymentId() + " not notified to order " + event.getOrderId()
                        + " (attempt " + attempt + "): " + e.getMessage());
            }
            pause(attempt);
        }
        log.error("Payment " + event.getPaymentId() + " notification lost after " + maxAttempts + " attempts");
        return false;
    }

    private void markNotified(String paymentId) {
        try {
            repository.findByPublicId(paymentId).ifPresent(payment -> {
                payment.notified(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
                repository.save(payment);
            });
        } catch (OptimisticLockingFailureException e) {
            log.warn("Payment " + paymentId + ": notifiedAt not recorded (concurrent change)");
        }
    }

    private void pause(int attempt) {
        if (attempt >= maxAttempts || backoffMs <= 0) {
            return;
        }
        try {
            Thread.sleep(backoffMs * attempt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
