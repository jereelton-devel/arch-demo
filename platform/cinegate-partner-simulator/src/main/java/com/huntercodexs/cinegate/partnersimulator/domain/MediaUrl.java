package com.huntercodexs.cinegate.partnersimulator.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * Address of an image, animation or video of a showtime (spec 036): poster (portrait) or banner (landscape).
 * Absolute http(s) URL with a host, at most 500 characters. The simulator stores only the address, never the file.
 */
public final class MediaUrl {

    public static final int MAX_LENGTH = 500;

    private final String value;

    private MediaUrl(String value) {
        this.value = value;
    }

    /** null or blank = no media. */
    public static MediaUrl ofNullable(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String url = value.trim();
        if (url.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("media URL too long");
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!(scheme.equals("http") || scheme.equals("https")) || uri.getHost() == null) {
                throw new IllegalArgumentException("media URL must be http(s)");
            }
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("invalid media URL");
        }
        return new MediaUrl(url);
    }

    public static String valueOf(MediaUrl url) {
        return url == null ? null : url.value;
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof MediaUrl && ((MediaUrl) other).value.equals(value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}
