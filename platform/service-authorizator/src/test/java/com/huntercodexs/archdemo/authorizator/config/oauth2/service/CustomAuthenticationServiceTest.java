package com.huntercodexs.archdemo.authorizator.config.oauth2.service;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CustomAuthenticationServiceTest {

    /*BCrypt ($2a$) of "1234567890", the same value used in database.sql*/
    private static final String HASH = "$2a$10$AZierLAvF8NO0QdBDU0yte3QoC0UnoF85SKaHnrOv0LQPGC43bnkK";

    @Test
    public void bcryptPasswords() {
        assertTrue(CustomAuthenticationService.isValidCredentials("1234567890", HASH));
        assertFalse(CustomAuthenticationService.isValidCredentials("wrong", HASH));
    }

    @Test
    public void legacyPlainTextPasswords() {
        assertTrue(CustomAuthenticationService.isValidCredentials("1234567890", "1234567890"));
        assertFalse(CustomAuthenticationService.isValidCredentials("wrong", "1234567890"));
    }

    @Test
    public void missingStoredPassword() {
        assertFalse(CustomAuthenticationService.isValidCredentials("1234567890", null));
    }
}
