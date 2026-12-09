package com.huntercodexs.cinegate.users.account;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.huntercodexs.cinegate.users.account.controller.AccountController;
import com.huntercodexs.cinegate.users.account.controller.AccountSecurityController;
import com.huntercodexs.cinegate.users.config.error.ApiError;
import com.huntercodexs.cinegate.users.config.error.ApiException;
import com.huntercodexs.cinegate.users.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.users.database.model.UserEntity;
import com.huntercodexs.cinegate.users.domain.AccountTokenPurpose;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spec 017 (step 1): HTTP contract of the account self-service with the real services over in-memory repositories,
 * mocked clients (AUTHORIZATOR, MAILER, SHORTENER) and a fixed clock.
 */
public class AccountSecurityFlowTest {

    private static final String API = "/huntercodexs/api/v1/cinegate/accounts";
    private static final String CUSTOMER = "X-Customer-Id";

    private AccountFixtures f;
    private MockMvc mvc;
    private UserEntity maria;

    @Before
    public void setUp() {
        f = new AccountFixtures();
        mvc = MockMvcBuilders.standaloneSetup(new AccountController(f.terms, f.service),
                        new AccountSecurityController(f.security))
                .addPlaceholderValue("api.prefix", "/huntercodexs/api/v1/cinegate")
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();
        maria = f.activeCustomer("maria@example.com", "529.982.247-25");
        maria.setName("Maria");
    }

    private ResultActions json(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions asMaria(MockHttpServletRequestBuilder request, String body) throws Exception {
        return json(request.header(CUSTOMER, maria.getPublicId()), body);
    }

    private static ResultActions error(ResultActions result, int status, int code) throws Exception {
        return result.andExpect(status().is(status)).andExpect(jsonPath("$.errorCode").value(code));
    }

    private ResultActions forgot(String email) throws Exception {
        return json(post(API + "/password/forgot"), "{\"email\":\"" + email + "\"}");
    }

    private ResultActions reset(String token, String password) throws Exception {
        return json(post(API + "/password/reset"), "{\"token\":\"" + token + "\",\"newPassword\":\"" + password + "\"}");
    }

    private ResultActions requestEmail(String email, String password) throws Exception {
        return asMaria(post(API + "/me/email"), "{\"newEmail\":\"" + email + "\",\"currentPassword\":\"" + password + "\"}");
    }

    private ResultActions confirm(String token) throws Exception {
        return json(post(API + "/email/confirmation"), "{\"token\":\"" + token + "\"}");
    }

    /* ---------- password reset ---------- */

    @Test
    public void forgotAnswersTheSameForAnyEmailAndOnlyAnActiveCustomerGetsTheLink() throws Exception {
        UserEntity pending = f.pendingUser("pending@example.com", "111.444.777-35");
        f.operatorUser("operator@example.com");
        String expected = forgot("maria@example.com").andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        for (String email : new String[]{"nobody@example.com", pending.getEmail(), "operator@example.com"}) {
            forgot(email).andExpect(status().isAccepted()).andExpect(content().string(expected));
        }
        verify(f.mailer, times(1)).send(eq(maria.getPublicId()), eq("Redefina sua senha - CineGate"), anyString());
        verify(f.mailer, never()).send(eq(pending.getPublicId()), anyString(), anyString());
        assertTrue(f.lastEmailBody().contains("http://app/reset-password?token=" + f.lastEmailedCode()));
        assertTrue(f.lastEmailBody().contains("válido por 60 min"));
    }

    @Test
    public void forgotUsesTheShortLinkWithTheValidityOfTheToken() throws Exception {
        when(f.shortLinks.shorten(startsWith("http://app/reset-password?token="), eq(java.time.Duration.ofMinutes(60))))
                .thenReturn(java.util.Optional.of("http://localhost:33001/s/abcdefABCDEF"));
        forgot("maria@example.com").andExpect(status().isAccepted());
        assertTrue(f.lastEmailBody().contains("http://localhost:33001/s/abcdefABCDEF\n"));
    }

    @Test
    public void forgotOncePerIntervalAndANewLinkEndsTheOldOne() throws Exception {
        forgot("maria@example.com");
        String first = f.lastEmailedCode();
        forgot("maria@example.com");
        verify(f.mailer, times(1)).send(anyString(), eq("Redefina sua senha - CineGate"), anyString());

        f.clock.advanceSeconds(61);
        forgot("maria@example.com");
        String second = f.lastEmailedCode();
        assertNotEquals(first, second);
        error(reset(first, "newSecret456"), 400, 2012);
        reset(second, "newSecret456").andExpect(status().isNoContent());
    }

    @Test
    public void resetChangesThePasswordOnceAndTellsTheCustomer() throws Exception {
        forgot("maria@example.com");
        String code = f.lastEmailedCode();

        reset(code, "newSecret456").andExpect(status().isNoContent());

        verify(f.credentials).changePassword(maria.getPublicId(), "newSecret456");
        verify(f.mailer).send(eq(maria.getPublicId()), eq("Sua senha foi alterada - CineGate"), anyString());
        error(reset(code, "otherSecret789"), 400, 2012);
        verify(f.credentials, times(1)).changePassword(anyString(), anyString());
    }

    @Test
    public void resetErrors() throws Exception {
        forgot("maria@example.com");
        String code = f.lastEmailedCode();

        error(reset("not-a-token", "newSecret456"), 400, 2012);
        error(reset(new String(new char[43]).replace("\0", "A"), "newSecret456"), 400, 2012);
        error(reset(code, "onlyletters"), 400, 2000);

        /*AUTHORIZATOR down: nothing changes here, the same link works again*/
        doThrow(new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE))
                .doNothing().when(f.credentials).changePassword(anyString(), anyString());
        error(reset(code, "newSecret456"), 502, 2008);
        reset(code, "newSecret456").andExpect(status().isNoContent());

        forgot("maria@example.com");
        f.clock.advanceSeconds(61 * 60);
        forgot("maria@example.com");
        String expiredLater = f.lastEmailedCode();
        f.clock.advanceSeconds(60 * 60);
        error(reset(expiredLater, "newSecret456"), 400, 2012);
    }

    @Test
    public void anEmailChangeLinkDoesNotResetThePassword() throws Exception {
        requestEmail("maria.nova@example.com", "secret123");
        error(reset(f.lastPendingEmailCode(), "newSecret456"), 400, 2012);
        verify(f.credentials, never()).changePassword(anyString(), anyString());
    }

    /* ---------- password change ---------- */

    private ResultActions changePassword(String current, String newPassword) throws Exception {
        return asMaria(put(API + "/me/password"),
                "{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + newPassword + "\"}");
    }

    @Test
    public void changePasswordChecksTheCurrentOneFirst() throws Exception {
        changePassword("secret123", "newSecret456").andExpect(status().isNoContent());

        org.mockito.InOrder order = inOrder(f.credentials);
        order.verify(f.credentials).checkPassword(maria.getPublicId(), "secret123");
        order.verify(f.credentials).changePassword(maria.getPublicId(), "newSecret456");
        verify(f.mailer).send(eq(maria.getPublicId()), eq("Sua senha foi alterada - CineGate"), anyString());
    }

    @Test
    public void changePasswordErrors() throws Exception {
        error(json(put(API + "/me/password"), "{\"currentPassword\":\"secret123\",\"newPassword\":\"newSecret456\"}"),
                401, 2009);
        error(changePassword("secret123", "weak"), 400, 2000);
        error(changePassword("secret123", "secret123"), 422, 2016);

        doThrow(new ApiException(ApiError.CURRENT_PASSWORD_MISMATCH))
                .doThrow(new ApiException(ApiError.ACCOUNT_LOCKED))
                .when(f.credentials).checkPassword(anyString(), anyString());
        error(changePassword("wrong1", "newSecret456"), 422, 2013);
        error(changePassword("wrong1", "newSecret456"), 423, 2015);
        verify(f.credentials, never()).changePassword(anyString(), anyString());
        verify(f.mailer, never()).send(anyString(), anyString(), anyString());
    }

    /* ---------- e-mail change ---------- */

    @Test
    public void emailChangeKeepsTheOwnerAndTheSessions() throws Exception {
        String owner = maria.getPublicId();
        Long internalId = maria.getId();

        requestEmail("Maria.Nova@Example.com", "secret123")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.email").value("maria@example.com"))
                .andExpect(jsonPath("$.pendingEmail").value("maria.nova@example.com"));
        verify(f.credentials).checkPassword(owner, "secret123");
        verify(f.mailer).sendToPendingEmail(eq(owner), eq("Confirme seu novo e-mail - CineGate"),
                argThat(body -> body.contains("http://app/confirm-email?token=")));
        mvc.perform(get(API + "/me").header(CUSTOMER, owner))
                .andExpect(jsonPath("$.email").value("maria@example.com"))
                .andExpect(jsonPath("$.pendingEmail").value("maria.nova@example.com"));

        /*the old address is told while it is still the address of the account (the MAILER reads it here)*/
        List<String> addressWhenTold = new ArrayList<>();
        doAnswer(i -> addressWhenTold.add(f.user(owner).getEmail()))
                .when(f.mailer).send(eq(owner), eq("Seu e-mail foi alterado - CineGate"), anyString());

        confirm(f.lastPendingEmailCode())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("maria.nova@example.com"));

        verify(f.credentials).changeEmail(owner, "maria.nova@example.com");
        assertEquals(java.util.Collections.singletonList("maria@example.com"), addressWhenTold);
        verify(f.mailer).send(eq(owner), eq("Seu e-mail foi alterado - CineGate"),
                argThat(body -> body.contains("m***@example.com") && !body.contains("maria.nova@")));
        UserEntity after = f.user(owner);
        assertEquals(internalId, after.getId());
        assertEquals("maria.nova@example.com", after.getEmail());
        assertNull(after.getPendingEmail());
        assertEquals(AccountFixtures.NOW, after.getEmailVerifiedAt());
        /*D4: the sessions stay (no password change in the AUTHORIZATOR)*/
        verify(f.credentials, never()).changePassword(anyString(), anyString());
        mvc.perform(get(API + "/me").header(CUSTOMER, owner))
                .andExpect(jsonPath("$.userId").value(owner))
                .andExpect(jsonPath("$.email").value("maria.nova@example.com"))
                .andExpect(jsonPath("$.pendingEmail").doesNotExist());
        error(confirm(f.lastPendingEmailCode()), 400, 2012);
    }

    @Test
    public void emailChangeRequestErrors() throws Exception {
        f.activeCustomer("joao@example.com", "111.444.777-35");
        error(json(post(API + "/me/email"), "{\"newEmail\":\"x@example.com\",\"currentPassword\":\"secret123\"}"), 401, 2009);
        error(requestEmail("not-an-email", "secret123"), 400, 2000);
        error(requestEmail("MARIA@example.com", "secret123"), 422, 2014);
        error(requestEmail("joao@example.com", "secret123"), 409, 2002);
        doThrow(new ApiException(ApiError.CURRENT_PASSWORD_MISMATCH))
                .when(f.credentials).checkPassword(anyString(), anyString());
        error(requestEmail("maria.nova@example.com", "wrong1"), 422, 2013);
        assertNull(maria.getPendingEmail());
        assertTrue(f.tokenTable.isEmpty());
        verify(f.mailer, never()).sendToPendingEmail(anyString(), anyString(), anyString());
    }

    @Test
    public void aNewRequestOrACancelEndsThePendingLink() throws Exception {
        requestEmail("maria.nova@example.com", "secret123");
        String first = f.lastPendingEmailCode();
        requestEmail("maria.outra@example.com", "secret123")
                .andExpect(jsonPath("$.pendingEmail").value("maria.outra@example.com"));
        String second = f.lastPendingEmailCode();
        error(confirm(first), 400, 2012);

        asMaria(delete(API + "/me/email"), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingEmail").doesNotExist());
        error(confirm(second), 400, 2012);
        asMaria(delete(API + "/me/email"), "").andExpect(status().isOk());
        verify(f.credentials, never()).changeEmail(anyString(), anyString());
        assertEquals("maria@example.com", maria.getEmail());
    }

    @Test
    public void confirmationErrorsLeaveTheAccountAsItWas() throws Exception {
        requestEmail("maria.nova@example.com", "secret123");
        String code = f.lastPendingEmailCode();

        error(confirm("bad"), 400, 2012);

        /*AUTHORIZATOR down: nothing changes here, the same link works again*/
        doThrow(new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE))
                .doNothing().when(f.credentials).changeEmail(anyString(), anyString());
        error(confirm(code), 502, 2008);
        assertEquals("maria@example.com", maria.getEmail());
        assertEquals("maria.nova@example.com", maria.getPendingEmail());
        confirm(code).andExpect(status().isOk());
    }

    @Test
    public void emailTakenMeanwhileIsRefusedOnTheConfirmation() throws Exception {
        requestEmail("maria.nova@example.com", "secret123");
        f.activeCustomer("maria.nova@example.com", "111.444.777-35");
        error(confirm(f.lastPendingEmailCode()), 409, 2002);
        verify(f.credentials, never()).changeEmail(anyString(), anyString());
        assertEquals("maria@example.com", maria.getEmail());
    }

    @Test
    public void expiredConfirmation() throws Exception {
        requestEmail("maria.nova@example.com", "secret123");
        f.clock.advanceSeconds(24 * 3600);
        error(confirm(f.lastPendingEmailCode()), 400, 2012);
        assertEquals(AccountTokenPurpose.EMAIL_CHANGE, f.tokenTable.get(0).getPurpose());
    }

    @Test
    public void tokensNeverReachTheResponses() throws Exception {
        requestEmail("maria.nova@example.com", "secret123")
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString(f.lastPendingEmailCode()))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("secret123"))));
    }
}
