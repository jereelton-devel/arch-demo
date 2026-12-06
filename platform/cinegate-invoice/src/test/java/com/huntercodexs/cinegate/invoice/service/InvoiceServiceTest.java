package com.huntercodexs.cinegate.invoice.service;

import com.huntercodexs.cinegate.invoice.config.error.ApiException;
import com.huntercodexs.cinegate.invoice.database.model.InvoiceEntity;
import com.huntercodexs.cinegate.invoice.database.repository.InvoiceRepository;
import com.huntercodexs.cinegate.invoice.domain.OrderId;
import com.huntercodexs.cinegate.invoice.dto.InvoiceRequestDto;
import com.huntercodexs.cinegate.invoice.dto.InvoiceResponseDto;
import com.huntercodexs.cinegate.invoice.issuer.SimulatedInvoiceIssuer;
import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class InvoiceServiceTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    private InvoiceService service;
    private InvoiceRepository repository;

    @Before
    public void setUp() {
        repository = mock(InvoiceRepository.class);
        when(repository.save(any(InvoiceEntity.class))).thenAnswer(i -> i.getArgument(0));
        service = new InvoiceService();
        service.repository = repository;
        service.issuer = new SimulatedInvoiceIssuer();
    }

    private static InvoiceRequestDto request() {
        InvoiceRequestDto request = new InvoiceRequestDto();
        request.setOrderId(uuid(3));
        request.setPartnerId(uuid(1));
        request.setAmount(new BigDecimal("64"));
        return request;
    }

    @Test
    public void invoiceIsIssuedOnBehalfOfThePartner() {
        InvoiceResponseDto response = service.issue(request());
        assertEquals(uuid(1), response.getPartnerId());
        assertEquals(new BigDecimal("64.00"), response.getAmount());
        assertTrue(response.getNumber().startsWith("SIM-"));
        assertEquals("Ingressos de cinema - pedido " + uuid(3), response.getDescription());
    }

    @Test
    public void secondInvoiceOfTheSameOrderIsRejected() {
        when(repository.existsByOrderId(OrderId.of(uuid(3)))).thenReturn(true);
        try {
            service.issue(request());
            fail();
        } catch (ApiException e) {
            assertEquals(7002, e.getErrorCode());
        }
        verify(repository, never()).save(any(InvoiceEntity.class));
    }

    /*spec 002, B4: two concurrent issues of the same order pass the check; the unique key answers 7002, not 500*/
    @Test
    public void concurrentInvoiceOfTheSameOrderIsRejectedAsAlreadyIssued() {
        when(repository.save(any(InvoiceEntity.class))).thenThrow(new DataIntegrityViolationException("uk_invoices_order"));
        try {
            service.issue(request());
            fail();
        } catch (ApiException e) {
            assertEquals(7002, e.getErrorCode());
        }
    }
}
