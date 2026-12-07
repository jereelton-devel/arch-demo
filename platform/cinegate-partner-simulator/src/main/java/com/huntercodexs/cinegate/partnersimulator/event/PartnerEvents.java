package com.huntercodexs.cinegate.partnersimulator.event;

import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantContext;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.Tenants;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ShowtimeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationAdapter;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;

/**
 * Publishes partner events only after the transaction that produced them commits (a rolled back change is never
 * announced to the platform). Outside a transaction the event is published immediately.
 */
@Component
public class PartnerEvents {

    @Autowired
    PlatformNotifier notifier;

    /*spec 036: the cinema of the event is the one of its showtime (absent in some tests)*/
    @Autowired(required = false)
    ShowtimeRepository showtimes;

    @Autowired(required = false)
    Tenants tenants;

    public void publishAfterCommit(PartnerEvent event) {
        event.fromTenant(tenantOf(event.getShowtimeId()));
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            notifier.publish(event);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
            @Override
            public void afterCommit() {
                notifier.publish(event);
            }
        });
    }

    /** The cinema of a showtime id; the request cinema (or none) when the showtime is unknown. */
    public String tenantOf(String showtimeId) {
        if (showtimes != null && showtimeId != null && showtimeId.matches("\\d{1,18}")) {
            Optional<ShowtimeEntity> showtime = showtimes.findById(Long.valueOf(showtimeId));
            if (showtime.isPresent()) {
                return showtime.get().getTenant();
            }
        }
        String current = TenantContext.code();
        return current != null || tenants == null ? current : tenants.main().getCode();
    }
}
