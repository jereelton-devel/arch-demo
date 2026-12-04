package com.huntercodexs.archdemo.invoice.issuer;

import com.huntercodexs.archdemo.invoice.domain.InvoiceDraft;
import com.huntercodexs.archdemo.invoice.domain.IssuedInvoice;

/**
 * External invoice issuer (e.g. the city service of electronic invoices). The platform uses a simulated one.
 */
public interface InvoiceIssuer {

    IssuedInvoice issue(InvoiceDraft draft);
}
