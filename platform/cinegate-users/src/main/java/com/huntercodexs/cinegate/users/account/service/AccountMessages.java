package com.huntercodexs.cinegate.users.account.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

/**
 * Texts of the account e-mails (spec 017, R13), out of the Java code: {@code messages/account_<locale>.properties},
 * read as UTF-8. pt-BR while the choice of language of the customer does not exist. Placeholders {@code {name}} are
 * replaced as plain text (no MessageFormat quoting rules).
 */
@Component
public class AccountMessages {

    static final String DEFAULT_LOCALE = "pt_BR";

    private final Properties texts = new Properties();

    public AccountMessages() {
        this(DEFAULT_LOCALE);
    }

    AccountMessages(String locale) {
        String path = "messages/account_" + locale + ".properties";
        try (Reader in = new InputStreamReader(new ClassPathResource(path).getInputStream(), StandardCharsets.UTF_8)) {
            texts.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Account messages not found: " + path, e);
        }
    }

    public String text(String key, Map<String, ?> values) {
        String text = texts.getProperty(key);
        if (text == null) {
            throw new IllegalStateException("Account message not found: " + key);
        }
        for (Map.Entry<String, ?> value : values.entrySet()) {
            text = text.replace("{" + value.getKey() + "}", String.valueOf(value.getValue()));
        }
        return text;
    }

    public String subject(String message) {
        return text(message + ".subject", java.util.Collections.<String, Object>emptyMap());
    }

    public String body(String message, Map<String, ?> values) {
        return text(message + ".body", values);
    }
}
