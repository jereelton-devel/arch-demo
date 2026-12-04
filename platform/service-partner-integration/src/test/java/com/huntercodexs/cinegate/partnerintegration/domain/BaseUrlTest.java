package com.huntercodexs.cinegate.partnerintegration.domain;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class BaseUrlTest {

    @Test
    public void resolvesPathsWithoutDoubleSlash() {
        assertEquals("https://partner.example.com/api/x", BaseUrl.of("https://partner.example.com/").resolve("/api/x"));
        assertEquals("http://localhost:33010/a", BaseUrl.of("http://localhost:33010").resolve("/a"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsOtherSchemes() {
        BaseUrl.of("ftp://partner.example.com");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsCredentialsInTheUrl() {
        BaseUrl.of("https://user:pass@partner.example.com");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsQuery() {
        BaseUrl.of("https://partner.example.com?x=1");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsRelativeUrl() {
        BaseUrl.of("/partner");
    }
}
