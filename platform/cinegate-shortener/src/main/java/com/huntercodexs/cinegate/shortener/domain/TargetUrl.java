package com.huntercodexs.cinegate.shortener.domain;

import lombok.EqualsAndHashCode;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Collection;
import java.util.Locale;

/**
 * Target of a short link (spec 041, R3): an absolute http/https URL, without credentials, at most
 * {@link #MAX_LENGTH} characters, whose origin is one of the allowed origins (no open redirect). Invalid values raise
 * {@link IllegalArgumentException}.
 */
@EqualsAndHashCode
public final class TargetUrl {

    public static final int MAX_LENGTH = 2048;

    private final String value;

    private TargetUrl(String value) {
        this.value = value;
    }

    public static TargetUrl of(String value, Collection<String> allowedOrigins) {
        if (value == null || value.isEmpty() || value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("target URL is empty or too long");
        }
        String origin = originOf(value);
        if (!allowedOrigins.contains(origin)) {
            throw new IllegalArgumentException("origin not allowed: " + origin);
        }
        return new TargetUrl(value);
    }

    /**
     * Normalized origin of an absolute URL: lower-case scheme and host, port only when not the default one
     * ({@code http://localhost:4200}, {@code https://app.cinegate.com}). Also used for the configured origins.
     */
    public static String originOf(String url) {
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("malformed URL");
        }
        String scheme = uri.getScheme() == null ? null : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw new IllegalArgumentException("only http and https URLs");
        }
        if (uri.getHost() == null || uri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("URL without host or with credentials");
        }
        int port = uri.getPort();
        boolean defaultPort = port == -1 || ("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443);
        return scheme + "://" + uri.getHost().toLowerCase(Locale.ROOT) + (defaultPort ? "" : ":" + port);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
