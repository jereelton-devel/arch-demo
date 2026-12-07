package com.huntercodexs.cinegate.partnersimulator.domain;

import org.junit.Test;

import static org.junit.Assert.*;

public class MediaUrlTest {

    @Test
    public void acceptsAbsoluteHttpUrls() {
        assertEquals("https://cdn.example.com/a.png", MediaUrl.ofNullable(" https://cdn.example.com/a.png ").value());
        assertEquals("http://localhost:4300/media/banners/x.mp4",
                MediaUrl.valueOf(MediaUrl.ofNullable("http://localhost:4300/media/banners/x.mp4")));
    }

    @Test
    public void blankIsNoMedia() {
        assertNull(MediaUrl.ofNullable(null));
        assertNull(MediaUrl.ofNullable("  "));
        assertNull(MediaUrl.valueOf(null));
    }

    @Test
    public void rejectsOtherSchemesRelativeAndLongUrls() {
        for (String url : new String[]{"javascript:alert(1)", "file:///etc/passwd", "data:image/png;base64,AA",
                "/media/a.png", "ftp://host/a.png", "http:///a.png", "http://a b/c.png"}) {
            try {
                MediaUrl.ofNullable(url);
                fail(url);
            } catch (IllegalArgumentException expected) {
                // ok
            }
        }
        StringBuilder longUrl = new StringBuilder("http://h/");
        while (longUrl.length() <= MediaUrl.MAX_LENGTH) {
            longUrl.append('a');
        }
        try {
            MediaUrl.ofNullable(longUrl.toString());
            fail();
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }
}
