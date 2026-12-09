package com.huntercodexs.cinegate.users.account;

import com.huntercodexs.cinegate.users.account.service.AccountMessages;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

/*Spec 017 (R13): texts of the account e-mails out of the Java code, in pt-BR*/
public class AccountMessagesTest {

    private final AccountMessages messages = new AccountMessages();

    @Test
    public void verificationTextIsTheOneOfTheSignUpBeforeTheMove() {
        Map<String, Object> values = new HashMap<>();
        values.put("name", "Maria");
        values.put("hours", 24L);
        values.put("link", "http://localhost:33001/s/abcdefABCDEF");
        values.put("token", "TOKEN");
        assertEquals("Confirme seu e-mail - CineGate", messages.subject("verification"));
        assertEquals("Olá, Maria!\n\n"
                + "Para ativar sua conta, abra o link abaixo (válido por 24 h):\n"
                + "http://localhost:33001/s/abcdefABCDEF\n\n"
                + "Ou informe o código no app:\n"
                + "Token: TOKEN\n\n"
                + "Se você não criou esta conta, ignore este e-mail.", messages.body("verification", values));
    }

    @Test
    public void everyAccountEmailHasSubjectAndBodyWithoutPlaceholdersLeft() {
        Map<String, Object> values = new HashMap<>();
        for (String key : new String[]{"name", "hours", "minutes", "link", "token", "newEmail"}) {
            values.put(key, "x");
        }
        for (String message : new String[]{"verification", "password-reset", "password-changed", "email-change",
                "email-changed"}) {
            assertFalse(message, messages.subject(message).isEmpty());
            String body = messages.body(message, values);
            assertTrue(message, body.startsWith("Olá, x!"));
            assertFalse(message + ": " + body, body.contains("{"));
        }
    }

    @Test(expected = IllegalStateException.class)
    public void unknownMessage() {
        messages.subject("nope");
    }
}
