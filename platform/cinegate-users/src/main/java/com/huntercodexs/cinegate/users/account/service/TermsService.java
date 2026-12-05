package com.huntercodexs.cinegate.users.account.service;

import com.huntercodexs.cinegate.users.account.dto.TermsDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Terms of use in force (spec 015): version from users.terms.version, text from terms/terms-{version}.md. Loaded
 * once at startup; a missing file stops the service (no sign-up without terms).
 */
@Service
public class TermsService {

    private final TermsDto current;

    public TermsService(@Value("${users.terms.version}") String version) {
        if (version == null || !version.trim().matches("[A-Za-z0-9._-]{1,20}")) {
            throw new IllegalStateException("users.terms.version must have 1-20 letters, digits, '.', '_' or '-'");
        }
        String trimmed = version.trim();
        this.current = new TermsDto(trimmed, load("terms/terms-" + trimmed + ".md"));
    }

    private static String load(String path) {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return StreamUtils.copyToString(in, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Terms of use not found: " + path, e);
        }
    }

    public TermsDto current() {
        return current;
    }

    public String version() {
        return current.getVersion();
    }

    /*Sign-up must accept exactly the version in force*/
    public boolean isCurrent(String acceptedVersion) {
        return acceptedVersion != null && acceptedVersion.trim().equals(current.getVersion());
    }
}
