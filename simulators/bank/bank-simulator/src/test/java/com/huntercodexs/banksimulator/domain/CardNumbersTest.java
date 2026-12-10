package com.huntercodexs.banksimulator.domain;

import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.CardEntity;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.Assert.*;

/** Numbers of the virtual debit card (spec 043). */
public class CardNumbersTest {

    @Test
    public void newNumbersHaveTheBinAndAValidLuhnDigit() {
        for (int i = 0; i < 50; i++) {
            String number = CardNumbers.newNumber("506799");
            assertTrue(number, number.matches("506799\\d{10}"));
            assertTrue(number, CardNumbers.luhn(number));
        }
        assertTrue(CardNumbers.luhn("4111111111111111"));
        assertFalse(CardNumbers.luhn("4111111111111112"));
        assertFalse(CardNumbers.luhn("12ab"));
        assertEquals("5067991234567890", CardNumbers.digits("5067 9912-3456 7890"));
        assertTrue(CardNumbers.newCvv().matches("\\d{3}"));
        assertTrue(CardNumbers.newAuthorizationCode().matches("[A-Z2-9]{10}"));
    }

    @Test
    public void expiryIsTheEndOfTheMonth() {
        assertEquals("12/31", CardNumbers.expiryFrom(LocalDate.of(2026, 12, 9), 5));
        assertFalse(CardNumbers.isExpired("12/31", LocalDate.of(2031, 12, 31)));
        assertTrue(CardNumbers.isExpired("12/31", LocalDate.of(2032, 1, 1)));
        assertTrue(CardNumbers.isExpired("13/31", LocalDate.of(2026, 1, 1)));
    }

    @Test
    public void hmacDependsOnTheSecretAndACanceledCardStaysCanceled() {
        assertEquals(64, CardNumbers.hmac("a", "x").length());
        assertNotEquals(CardNumbers.hmac("a", "x"), CardNumbers.hmac("b", "x"));
        CardEntity card = CardEntity.issue(AccountEntity.open("0001", "1", "M", "h", BigDecimal.ONE,
                LocalDateTime.now()), "n", "1234", "12/31", "c", LocalDateTime.now());
        card.block();
        assertEquals(CardStatus.BLOCKED, card.getStatus());
        card.cancel();
        try {
            card.unblock();
            fail("a canceled card cannot be unblocked");
        } catch (IllegalStateException expected) {
            // expected
        }
    }
}
