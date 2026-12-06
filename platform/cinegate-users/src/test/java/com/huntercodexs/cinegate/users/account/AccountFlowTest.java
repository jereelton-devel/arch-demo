package com.huntercodexs.cinegate.users.account;

import com.huntercodexs.cinegate.users.account.controller.AccountController;
import com.huntercodexs.cinegate.users.account.service.TermsService;
import com.huntercodexs.cinegate.users.config.error.ApiExceptionHandler;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/*HTTP contract of /accounts (spec 015) with the real AccountService over mocked repositories and clients*/
public class AccountFlowTest {

    private static final String API = "/huntercodexs/api/v1/cinegate/accounts";
    private static final String SIGN_UP = "{\"name\":\"Maria da Silva\",\"email\":\"maria@example.com\","
            + "\"password\":\"%s\",\"document\":\"%s\",\"phone\":\"12999998888\",\"birthDate\":\"1990-05-20\","
            + "\"postalCode\":\"12090-002\",\"number\":\"100\",\"acceptedTermsVersion\":\"%s\"}";

    private AccountFixtures f;
    private MockMvc mvc;

    @Before
    public void setUp() {
        f = new AccountFixtures();
        mvc = MockMvcBuilders.standaloneSetup(new AccountController(new TermsService("1.0"), f.service))
                .addPlaceholderValue("api.prefix", "/huntercodexs/api/v1/cinegate")
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();
    }

    private ResultActions post(String path, String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(API + path)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions signUp(String password, String cpf, String terms) throws Exception {
        return post("/sign-up", String.format(SIGN_UP, password, cpf, terms));
    }

    @Test
    public void signUpVerifyAndProfile() throws Exception {
        signUp("secret123", "529.982.247-25", "1.0")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(f.userTable.get(101L).getPublicId()))
                .andExpect(jsonPath("$.email").value("maria@example.com"))
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"))
                .andExpect(content().string(not(containsString("secret123"))));

        post("/verification", "{\"token\":\"" + f.lastEmailedToken() + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        post("/verification", "{\"token\":\"" + f.lastEmailedToken() + "\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(2006));

        mvc.perform(get(API + "/me").header("X-Customer-Id", f.userTable.get(101L).getPublicId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(f.userTable.get(101L).getPublicId()))
                .andExpect(jsonPath("$.document").value("***.982.247-**"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(put(API + "/me").header("X-Customer-Id", f.userTable.get(101L).getPublicId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Maria Souza\",\"phone\":\"12988887777\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Maria Souza"))
                .andExpect(jsonPath("$.email").value("maria@example.com"));
    }

    @Test
    public void signUpValidation() throws Exception {
        signUp("onlyletters", "529.982.247-25", "1.0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(2000))
                .andExpect(jsonPath("$.message", containsString("password")));
        signUp("secret123", "529.982.247-26", "1.0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(2000));
        signUp("secret123", "529.982.247-25", "0.9")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(2003));
        verify(f.users, never()).saveAndFlush(any());
    }

    @Test
    public void signUpConflictsAndDownstreamFailures() throws Exception {
        f.pendingUser("other@example.com", "529.982.247-25");
        signUp("secret123", "529.982.247-25", "1.0")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(2004));

        f.userTable.clear();
        when(f.addresses.create(anyString(), any(), any(), any())).thenThrow(
                new com.huntercodexs.cinegate.users.config.error.ApiException(
                        com.huntercodexs.cinegate.users.config.error.ApiError.SIGN_UP_SERVICE_FAILURE));
        signUp("secret123", "529.982.247-25", "1.0")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.errorCode").value(2008));
        org.junit.Assert.assertTrue(f.userTable.isEmpty());
    }

    @Test
    public void verificationAndResendErrors() throws Exception {
        post("/verification", "{\"token\":\"invalid\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(2005));
        post("/verification", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(2000));
        post("/verification/resend", "{\"email\":\"nobody@example.com\"}")
                .andExpect(status().isAccepted());
        post("/verification/resend", "{\"email\":\"not-an-email\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    public void profileWithoutCustomer() throws Exception {
        mvc.perform(get(API + "/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(2009));
        mvc.perform(put(API + "/me").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"x\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(2009));
    }
}
