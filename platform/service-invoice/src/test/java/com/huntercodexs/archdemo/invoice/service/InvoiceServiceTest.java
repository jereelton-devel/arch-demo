package com.huntercodexs.archdemo.invoice.service;

import com.huntercodexs.archdemo.invoice.config.error.ApiException;
import com.huntercodexs.archdemo.invoice.database.model.InvoiceEntity;
import com.huntercodexs.archdemo.invoice.database.repository.InvoiceRepository;
import com.huntercodexs.archdemo.invoice.domain.OrderId;
import com.huntercodexs.archdemo.invoice.dto.InvoiceRequestDto;
import com.huntercodexs.archdemo.invoice.dto.InvoiceResponseDto;
import com.huntercodexs.archdemo.invoice.issuer.SimulatedInvoiceIssuer;
import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class InvoiceServiceTest {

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
        request.setOrderId(3L);
        request.setPartnerId(1L);
        request.setAmount(new BigDecimal("64"));
        return request;
    }

    @Test
    public void invoiceIsIssuedOnBehalfOfThePartner() {
        InvoiceResponseDto response = service.issue(request());
        assertEquals(Long.valueOf(1), response.getPartnerId());
        assertEquals(new BigDecimal("64.00"), response.getAmount());
        assertTrue(response.getNumber().startsWith("SIM-"));
        assertEquals("Ingressos de cinema - pedido 3", response.getDescription());
    }

    @Test
    public void secondInvoiceOfTheSameOrderIsRejected() {
        when(repository.existsByOrderId(OrderId.of(3L))).thenReturn(true);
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
