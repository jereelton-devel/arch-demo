package com.huntercodexs.cinegate.postalcode.service;

import com.huntercodexs.cinegate.postalcode.config.codexsresponser.exception.CodexsResponserException;
import org.junit.Test;

public class WebhookValidatorTest {

    private static WebhookValidator validator(boolean blockPrivateNetwork) {
        WebhookValidator validator = new WebhookValidator();
        validator.blockPrivateNetwork = blockPrivateNetwork;
        return validator;
    }

    @Test
    public void acceptsHttpAndHttpsWhenPrivateNetworkIsAllowed() {
        validator(false).validate("http://localhost:9000/receptor");
        validator(false).validate("https://127.0.0.1/receptor");
    }

    @Test(expected = CodexsResponserException.class)
    public void rejectsOtherSchemes() {
        validator(false).validate("file:///etc/passwd");
    }

    @Test(expected = CodexsResponserException.class)
    public void rejectsInvalidUrls() {
        validator(false).validate("not a url");
    }

    @Test(expected = CodexsResponserException.class)
    public void rejectsUserInfo() {
        validator(false).validate("http://user:pass@example.com/receptor");
    }

    @Test(expected = CodexsResponserException.class)
    public void rejectsLoopbackWhenBlocked() {
        validator(true).validate("http://127.0.0.1:8080/receptor");
    }

    @Test(expected = CodexsResponserException.class)
    public void rejectsPrivateNetworkWhenBlocked() {
        validator(true).validate("http://10.0.0.5/receptor");
    }
}
