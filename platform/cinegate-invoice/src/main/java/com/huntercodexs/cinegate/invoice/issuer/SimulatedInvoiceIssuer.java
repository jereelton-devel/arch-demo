package com.huntercodexs.cinegate.invoice.issuer;

import com.huntercodexs.cinegate.invoice.domain.InvoiceDraft;
import com.huntercodexs.cinegate.invoice.domain.InvoiceNumber;
import com.huntercodexs.cinegate.invoice.domain.IssuedInvoice;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Simulated invoice issuer (SIMULADOR): always issues, with number "SIM-{year}-{8 hex}" and a random
 * verification code. Nothing is sent to a real tax authority.
 */
@Slf4j
@Component
public class SimulatedInvoiceIssuer implements InvoiceIssuer {

    private final Clock clock;

    public SimulatedInvoiceIssuer() {
        this(Clock.systemUTC());
    }

    SimulatedInvoiceIssuer(Clock clock) {
        this.clock = clock;
    }

    @Override
    public IssuedInvoice issue(InvoiceDraft draft) {
        InvoiceNumber number = InvoiceNumber.of("SIM-" + LocalDate.now(clock).getYear() + "-" + randomHex(8));
        log.info("Simulated issuer: invoice " + number + " for order " + draft.getOrderId());
        return new IssuedInvoice(number, randomHex(12));
    }

    private static String randomHex(int size) {
        return UUID.randomUUID().toString().replace("-", "").substring(0, size).toUpperCase();
    }
}
