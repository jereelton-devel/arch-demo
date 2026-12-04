package com.huntercodexs.archdemo.users.database.model;

import com.huntercodexs.archdemo.users.domain.AccountStatus;
import com.huntercodexs.archdemo.users.domain.Cpf;
import com.huntercodexs.archdemo.users.domain.VerificationToken;
import org.junit.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.Assert.*;

public class AccountModelTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0, 0);
    private static final String HASH = VerificationToken.generate().hash();

    @Test
    public void operatorUsersAreActiveByDefault() {
        UserEntity user = new UserEntity();
        assertEquals(AccountStatus.ACTIVE, user.getStatus());
        assertTrue(user.isActive());
        assertNull(user.getDocument());
    }

    @Test
    public void selfSignUpStartsPending() {
        UserEntity user = UserEntity.pendingCustomer(Cpf.of("52998224725"), "1.0", NOW);
        assertEquals(AccountStatus.PENDING_VERIFICATION, user.getStatus());
        assertFalse(user.isActive());
        assertEquals("1.0", user.getTermsVersion());
        assertEquals(NOW, user.getTermsAcceptedAt());
        assertEquals(NOW, user.getCreatedAt());
        assertNull(user.getEmailVerifiedAt());
    }

    @Test
    public void selfSignUpNeedsCpfAndTerms() {
        for (Object[] args : new Object[][]{{null, "1.0"}, {Cpf.of("52998224725"), null}, {Cpf.of("52998224725"), " "}}) {
            try {
                UserEntity.pendingCustomer((Cpf) args[0], (String) args[1], NOW);
                fail("accepted " + args[0] + "/" + args[1]);
            } catch (IllegalArgumentException expected) {
                // ok
            }
        }
    }

    @Test
    public void verifyEmailActivatesOnce() {
        UserEntity user = UserEntity.pendingCustomer(Cpf.of("52998224725"), "1.0", NOW);
        user.verifyEmail(NOW.plusMinutes(5));
        assertTrue(user.isActive());
        assertEquals(NOW.plusMinutes(5), user.getEmailVerifiedAt());
        assertEquals(NOW.plusMinutes(5), user.getUpdatedAt());
        try {
            user.verifyEmail(NOW.plusMinutes(6));
            fail("verified twice");
        } catch (IllegalStateException expected) {
            assertEquals(NOW.plusMinutes(5), user.getEmailVerifiedAt());
        }
    }

    @Test
    public void verificationTokenExpiresAndIsSingleUse() {
        EmailVerificationEntity verification = EmailVerificationEntity.issue(7L, HASH, NOW, Duration.ofHours(24));
        assertEquals(NOW.plusHours(24), verification.getExpiresAt());
        assertTrue(verification.isUsable(NOW.plusHours(23)));
        assertFalse(verification.isUsable(NOW.plusHours(24)));

        verification.use(NOW.plusHours(1));
        verification.use(NOW.plusHours(2));
        assertEquals(NOW.plusHours(1), verification.getUsedAt());
        assertFalse(verification.isUsable(NOW.plusHours(1)));
    }

    @Test
    public void verificationTokenStoresOnlyAHash() {
        for (String invalid : new String[]{null, "plain-token", HASH.toUpperCase(), HASH.substring(1)}) {
            try {
                EmailVerificationEntity.issue(7L, invalid, NOW, Duration.ofHours(24));
                fail("accepted " + invalid);
            } catch (IllegalArgumentException expected) {
                // ok
            }
        }
        try {
            EmailVerificationEntity.issue(7L, HASH, NOW, Duration.ZERO);
            fail("accepted zero ttl");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }
}
