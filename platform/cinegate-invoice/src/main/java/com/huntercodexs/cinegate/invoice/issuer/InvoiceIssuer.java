package com.huntercodexs.cinegate.invoice.issuer;

import com.huntercodexs.cinegate.invoice.domain.InvoiceDraft;
import com.huntercodexs.cinegate.invoice.domain.IssuedInvoice;

/**
 * External invoice issuer (e.g. the city service of electronic invoices). The platform uses a simulated one.
 */
public interface InvoiceIssuer {

    IssuedInvoice issue(InvoiceDraft draft);
}
