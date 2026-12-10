package com.huntercodexs.banksimulator.demo;

import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.repository.AccountRepository;
import com.huntercodexs.banksimulator.service.SessionService;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class DemoAccountsTest {

    @Test
    public void missingDemoAccountsAreCreatedOnceWithTheDemoPasswordAndBalance() {
        DemoAccounts demo = new DemoAccounts();
        demo.accounts = mock(AccountRepository.class);
        demo.clock = Clock.fixed(Instant.parse("2026-12-09T22:00:00Z"), ZoneOffset.UTC);
        when(demo.accounts.findByBranchAndNumber(any(), any())).thenReturn(Optional.empty());
        when(demo.accounts.findByBranchAndNumber(eq("0001"), eq("65432-1")))
                .thenReturn(Optional.of(mock(AccountEntity.class)));

        demo.run(null);

        ArgumentCaptor<AccountEntity> saved = ArgumentCaptor.forClass(AccountEntity.class);
        verify(demo.accounts, times(1)).save(saved.capture());
        AccountEntity maria = saved.getValue();
        assertEquals("12345-6", maria.getNumber());
        assertEquals(new BigDecimal("1000.00"), maria.getBalance());
        assertTrue(SessionService.PASSWORDS.matches("123456", maria.getPasswordHash()));

        demo.enabled = false;
        demo.run(null);
        verify(demo.accounts, times(1)).save(any());
    }
}
