package com.huntercodexs.cinegate.users.account;

import com.huntercodexs.cinegate.users.account.dto.AccountDto;
import com.huntercodexs.cinegate.users.account.dto.AccountStatusDto;
import com.huntercodexs.cinegate.users.account.dto.ProfileRequestDto;
import com.huntercodexs.cinegate.users.account.dto.SignUpRequestDto;
import com.huntercodexs.cinegate.users.config.error.ApiError;
import com.huntercodexs.cinegate.users.config.error.ApiException;
import com.huntercodexs.cinegate.users.database.model.EmailVerificationEntity;
import com.huntercodexs.cinegate.users.database.model.UserEntity;
import com.huntercodexs.cinegate.users.domain.AccountStatus;
import com.huntercodexs.cinegate.users.domain.VerificationToken;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InOrder;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;

import static com.huntercodexs.cinegate.users.account.AccountFixtures.NOW;
import static com.huntercodexs.cinegate.users.account.AccountFixtures.signUp;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class AccountServiceTest {

    private AccountFixtures f;

    @Before
    public void setUp() {
        f = new AccountFixtures();
    }

    private static void assertError(ApiError expected, Runnable call) {
        try {
            call.run();
            fail("expected " + expected);
        } catch (ApiException e) {
            assertEquals(expected.getErrorCode(), e.getErrorCode());
        }
    }

    /* ---------- sign-up ---------- */

    @Test
    public void signUpCreatesPendingAccountAddressCredentialAndSendsTheToken() {
        AccountStatusDto created = f.service.signUp(signUp(" Maria@Example.com "));

        assertEquals(AccountStatus.PENDING_VERIFICATION, created.getStatus());
        assertEquals("maria@example.com", created.getEmail());
        UserEntity user = f.user(created.getUserId());
        assertEquals("Maria da Silva", user.getName());
        assertEquals("52998224725", user.getDocument().value());
        assertEquals("1.0", user.getTermsVersion());
        assertEquals(NOW, user.getTermsAcceptedAt());

        InOrder order = inOrder(f.users, f.addresses, f.credentials, f.mailer);
        order.verify(f.users).saveAndFlush(any());
        order.verify(f.addresses).create(created.getUserId(), "12090-002", "100", "Apto 12");
        order.verify(f.credentials).create(created.getUserId(), "maria@example.com", "secret123");
        order.verify(f.mailer).send(eq(created.getUserId()), anyString(), anyString());

        /*only the hash is stored, and it is the hash of the emailed token*/
        String token = f.lastEmailedToken();
        assertEquals(1, f.verificationTable.size());
        EmailVerificationEntity verification = f.verificationTable.get(0);
        assertEquals(VerificationToken.of(token).hash(), verification.getTokenHash());
        assertNotEquals(token, verification.getTokenHash());
        assertEquals(NOW.plusHours(24), verification.getExpiresAt());
    }

    @Test
    public void signUpRequiresTheTermsInForce() {
        SignUpRequestDto request = signUp("maria@example.com");
        request.setAcceptedTermsVersion("0.9");
        assertError(ApiError.TERMS_NOT_ACCEPTED, () -> f.service.signUp(request));
        verify(f.users, never()).saveAndFlush(any());
        verifyZeroInteractions(f.addresses, f.credentials, f.mailer);
    }

    @Test(expected = IllegalArgumentException.class)
    public void signUpRejectsAnInvalidCpf() {
        SignUpRequestDto request = signUp("maria@example.com");
        request.setDocument("529.982.247-26");
        f.service.signUp(request);
    }

    @Test
    public void signUpRejectsTakenEmailAndCpf() {
        f.operatorUser("maria@example.com");
        assertError(ApiError.EMAIL_ALREADY_EXISTS, () -> f.service.signUp(signUp("MARIA@example.com")));

        f.pendingUser("other@example.com", AccountFixtures.CPF);
        assertError(ApiError.DOCUMENT_ALREADY_EXISTS, () -> f.service.signUp(signUp("new@example.com")));
        verifyZeroInteractions(f.addresses, f.credentials, f.mailer);
    }

    @Test
    public void concurrentSignUpLosingTheUniqueKey() {
        when(f.users.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_users_document"));
        assertError(ApiError.DOCUMENT_ALREADY_EXISTS, () -> f.service.signUp(signUp("maria@example.com")));
    }

    @Test
    public void addressFailureRemovesTheUser() {
        when(f.addresses.create(anyString(), any(), any(), any())).thenThrow(new ApiException(ApiError.ADDRESS_REJECTED));
        assertError(ApiError.ADDRESS_REJECTED, () -> f.service.signUp(signUp("maria@example.com")));
        assertTrue(f.userTable.isEmpty());
        verifyZeroInteractions(f.credentials, f.mailer);
    }

    @Test
    public void credentialFailureRemovesAddressAndUser() {
        doThrow(new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE)).when(f.credentials).create(anyString(), any(), any());
        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> f.service.signUp(signUp("maria@example.com")));
        assertTrue(f.userTable.isEmpty());
        verify(f.addresses).delete(AccountFixtures.ADDRESS_ID);
        verifyZeroInteractions(f.mailer);
        assertTrue(f.verificationTable.isEmpty());
    }

    @Test
    public void emailFailureKeepsTheAccount() {
        when(f.mailer.send(anyString(), any(), any())).thenReturn(false);
        AccountStatusDto created = f.service.signUp(signUp("maria@example.com"));
        assertTrue(f.user(created.getUserId()) != null);
        assertEquals(1, f.verificationTable.size());
        verify(f.credentials, never()).delete(anyString());
    }

    /* ---------- short link in the verification email (spec 041) ---------- */

    @Test
    public void verificationEmailCarriesTheShortLinkValidAsLongAsTheToken() {
        when(f.shortLinks.shorten(anyString(), any())).thenReturn(Optional.of("http://localhost:33001/s/Ab3dE6gH9jK2"));
        f.service.signUp(signUp("maria@example.com"));

        String token = f.lastEmailedToken();
        verify(f.shortLinks).shorten("http://app/verify?token=" + token, Duration.ofHours(24));
        String body = f.lastEmailBody();
        assertTrue(body, body.contains("\nhttp://localhost:33001/s/Ab3dE6gH9jK2\n"));
        assertFalse(body, body.contains("http://app/verify"));
        assertTrue(body, body.contains("Token: " + token));
    }

    @Test
    public void shortenerUnavailableSendsTheLongLink() {
        f.service.signUp(signUp("maria@example.com"));
        String body = f.lastEmailBody();
        assertTrue(body, body.contains("\nhttp://app/verify?token=" + f.lastEmailedToken() + "\n"));
    }

    /* ---------- verification ---------- */

    @Test
    public void verificationActivatesAccountAndCredential() {
        String userId = f.service.signUp(signUp("maria@example.com")).getUserId();
        f.clock.advanceSeconds(600);

        AccountStatusDto verified = f.service.verify(f.lastEmailedToken());

        assertEquals(AccountStatus.ACTIVE, verified.getStatus());
        verify(f.credentials).activate(userId);
        UserEntity user = f.user(userId);
        assertTrue(user.isActive());
        assertEquals(NOW.plusMinutes(10), user.getEmailVerifiedAt());
        assertNotNull(f.verificationTable.get(0).getUsedAt());
    }

    @Test
    public void verificationRejectsUnknownMalformedAndExpiredTokens() {
        f.service.signUp(signUp("maria@example.com"));
        String token = f.lastEmailedToken();

        assertError(ApiError.INVALID_VERIFICATION_TOKEN, () -> f.service.verify("not-a-token"));
        assertError(ApiError.INVALID_VERIFICATION_TOKEN, () -> f.service.verify(VerificationToken.generate().value()));
        f.clock.advanceSeconds(24 * 3600);
        assertError(ApiError.INVALID_VERIFICATION_TOKEN, () -> f.service.verify(token));
        verify(f.credentials, never()).activate(anyString());
    }

    @Test
    public void verificationOfAnActiveAccount() {
        f.service.signUp(signUp("maria@example.com"));
        String token = f.lastEmailedToken();
        f.service.verify(token);
        assertError(ApiError.ACCOUNT_ALREADY_VERIFIED, () -> f.service.verify(token));
    }

    @Test
    public void credentialActivationFailureChangesNothing() {
        String userId = f.service.signUp(signUp("maria@example.com")).getUserId();
        String token = f.lastEmailedToken();
        doThrow(new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE)).when(f.credentials).activate(userId);

        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> f.service.verify(token));
        assertFalse(f.user(userId).isActive());
        assertNull(f.verificationTable.get(0).getUsedAt());

        doNothing().when(f.credentials).activate(userId);
        assertEquals(AccountStatus.ACTIVE, f.service.verify(token).getStatus());
    }

    /* ---------- resend ---------- */

    @Test
    public void resendInvalidatesTheOldTokenAfterTheInterval() {
        f.service.signUp(signUp("maria@example.com"));
        String first = f.lastEmailedToken();

        f.service.resend("maria@example.com");
        assertEquals(1, f.verificationTable.size());

        f.clock.advanceSeconds(60);
        f.service.resend(" MARIA@example.com ");
        assertEquals(2, f.verificationTable.size());
        String second = f.lastEmailedToken();
        assertNotEquals(first, second);

        assertError(ApiError.INVALID_VERIFICATION_TOKEN, () -> f.service.verify(first));
        assertEquals(AccountStatus.ACTIVE, f.service.verify(second).getStatus());
    }

    @Test
    public void resendIsSilentForUnknownAndActiveAccounts() {
        f.operatorUser("operator@example.com");
        f.service.resend("nobody@example.com");
        f.service.resend("operator@example.com");
        verifyZeroInteractions(f.mailer);
        assertTrue(f.verificationTable.isEmpty());
    }

    /* ---------- profile ---------- */

    @Test
    public void meNeedsTheCustomerHeader() {
        for (String header : new String[]{null, "", "abc", "0", "-1", "1 OR 1=1", "101"}) {
            assertError(ApiError.CUSTOMER_REQUIRED, () -> f.service.me(header));
        }
        assertError(ApiError.USER_NOT_FOUND, () -> f.service.me("00000000-0000-4000-8000-000000000999"));
    }

    @Test
    public void meShowsTheMaskedCpfAndUpdatesTheProfile() {
        String userId = f.service.signUp(signUp("maria@example.com")).getUserId();

        AccountDto me = f.service.me(userId);
        assertEquals("***.982.247-**", me.getDocument());
        assertEquals("maria@example.com", me.getEmail());
        assertEquals(AccountStatus.PENDING_VERIFICATION, me.getStatus());

        ProfileRequestDto profile = new ProfileRequestDto();
        profile.setName(" Maria Souza ");
        profile.setPhone("12988887777");
        profile.setBirthDate(LocalDate.of(1991, 1, 2));
        AccountDto updated = f.service.updateMe(userId, profile);
        assertEquals("Maria Souza", updated.getName());
        assertEquals("12988887777", updated.getPhone());
        assertEquals("maria@example.com", updated.getEmail());
        assertEquals("52998224725", f.user(userId).getDocument().value());
    }
}
