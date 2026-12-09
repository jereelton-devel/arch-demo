package com.huntercodexs.banksimulator.domain;

import com.huntercodexs.banksimulator.config.error.ApiException;
import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.EntryEntity;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.Assert.*;

/** Balance, lock, statement lines and ids of the simulated bank (spec 042). */
public class BankDomainTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 22, 0);

    private static AccountEntity account(String balance) {
        return AccountEntity.open("0001", "12345-6", "Maria Silva", "hash", new BigDecimal(balance), NOW);
    }

    @Test
    public void debitAndCreditKeepTheBalanceNeverNegative() {
        AccountEntity account = account("100.00");
        account.debit(new BigDecimal("60.00"));
        assertEquals(new BigDecimal("40.00"), account.getBalance());
        try {
            account.debit(new BigDecimal("40.01"));
            fail("debit over the balance");
        } catch (ApiException e) {
            assertEquals(14013, e.getErrorCode());
        }
        assertEquals(new BigDecimal("40.00"), account.getBalance());
        account.credit(new BigDecimal("60.00"));
        assertEquals(new BigDecimal("100.00"), account.getBalance());
    }

    @Test
    public void threeWrongPasswordsLockForTheGivenMinutes() {
        AccountEntity account = account("1.00");
        assertFalse(account.registerFailure(NOW, 3, 15));
        assertFalse(account.registerFailure(NOW, 3, 15));
        assertTrue(account.registerFailure(NOW, 3, 15));
        assertTrue(account.isLocked(NOW.plusMinutes(14)));
        assertFalse(account.isLocked(NOW.plusMinutes(15)));
        account.clearFailures();
        assertFalse(account.isLocked(NOW));
        assertEquals(0, account.getFailedAttempts());
    }

    @Test
    public void pixSentEndsSettledOrReturnedOnlyOnce() {
        AccountEntity account = account("100.00");
        EntryEntity pix = EntryEntity.pixOut(account, "k1", "PIX-PARTNER-SIM|c|50.00", "Cine Demo", "Filme",
                new BigDecimal("50.00"), "E1", NOW);
        assertEquals(EntryStatus.PENDING_NOTICE, pix.getStatus());
        assertEquals(1, pix.noticeFailed(NOW, 30));
        assertEquals(NOW.plusSeconds(30), pix.getNextNoticeAt());
        pix.returnWith(ReturnReason.CHARGE_EXPIRED, NOW);
        assertEquals(EntryStatus.RETURNED, pix.getStatus());
        assertNull(pix.getNextNoticeAt());
        try {
            pix.settle(NOW);
            fail("a returned PIX cannot be settled");
        } catch (IllegalStateException expected) {
            // expected
        }
        EntryEntity back = EntryEntity.pixReturn(pix, NOW);
        assertEquals(EntryKind.PIX_RETURN, back.getKind());
        assertEquals(ReturnReason.CHARGE_EXPIRED, back.getReturnReason());
        assertEquals(new BigDecimal("50.00"), back.getAmount());
        assertEquals(EntryStatus.SETTLED, EntryEntity.deposit(account, BigDecimal.TEN, NOW).getStatus());
    }

    @Test
    public void amountsArePositiveWithTwoDecimals() {
        assertEquals(new BigDecimal("10.50"), Amounts.of(new BigDecimal("10.5")));
        for (String invalid : new String[]{"0", "-1", "1.001"}) {
            try {
                Amounts.of(new BigDecimal(invalid));
                fail(invalid);
            } catch (IllegalArgumentException expected) {
                // expected
            }
        }
    }

    @Test
    public void endToEndIdHasTheShapeOfTheRealOne() {
        String id = EndToEndId.next(NOW);
        assertEquals(32, id.length());
        assertTrue(id, id.matches("E99999999202612092200[a-z0-9]{11}"));
        assertNotEquals(id, EndToEndId.next(NOW));
    }
}
