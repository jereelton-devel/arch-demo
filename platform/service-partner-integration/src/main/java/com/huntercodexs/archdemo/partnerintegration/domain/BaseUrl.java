package com.huntercodexs.archdemo.partnerintegration.domain;

import lombok.EqualsAndHashCode;

import java.net.URI;
import java.net.URISyntaxException;

/**
 * Root URL of a partner system. Only http/https, with host, without credentials, query or fragment.
 * It comes from the partner registry only (never from a request), so callers cannot redirect the integration.
 */
@EqualsAndHashCode
public final class BaseUrl {

    private final String value;

    private BaseUrl(String value) {
        URI uri = parse(value);
        boolean httpScheme = "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
        if (!httpScheme || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("invalid partner base url: " + value);
        }
        this.value = value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    public static BaseUrl of(String value) {
        return new BaseUrl(value);
    }

    /** @param path absolute path starting with "/" */
    public String resolve(String path) {
        return value + path;
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }

    private static URI parse(String value) {
        try {
            return new URI(value == null ? "" : value.trim());
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("invalid partner base url: " + value);
        }
    }
}
