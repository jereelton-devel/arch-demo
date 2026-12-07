package com.huntercodexs.cinegate.partnerintegration.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * Media address sent by a partner (spec 036): poster or banner of a showtime. The platform only passes the address
 * on (it never downloads nor stores the file); anything that is not an absolute http(s) URL of at most 500 characters
 * is dropped, so a bad partner value never breaks the listing nor reaches the app (javascript:, data:, file:...).
 */
public final class MediaUrl {

    public static final int MAX_LENGTH = 500;

    private MediaUrl() {
    }

    /** The trimmed URL when acceptable, otherwise null. */
    public static String sanitize(String value) {
        if (value == null) {
            return null;
        }
        String url = value.trim();
        if (url.isEmpty() || url.length() > MAX_LENGTH) {
            return null;
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            boolean http = scheme.equals("http") || scheme.equals("https");
            return http && uri.getHost() != null ? url : null;
        } catch (URISyntaxException e) {
            return null;
        }
    }
}
