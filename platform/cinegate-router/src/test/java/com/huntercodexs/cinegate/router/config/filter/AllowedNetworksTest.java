package com.huntercodexs.cinegate.router.config.filter;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Spec 039 (R6): CIDR list of the networks allowed to reach the Spring Boot Admin through the router.
 */
public class AllowedNetworksTest {

    private final AllowedNetworks defaults =
            AllowedNetworks.parse("127.0.0.0/8, ::1/128, 10.0.0.0/8, 172.16.0.0/12, 192.168.0.0/16");

    @Test
    public void loopbackAndPrivateNetworksAreAllowed() {
        assertTrue(defaults.allows("127.0.0.1"));
        assertTrue(defaults.allows("::1"));
        assertTrue(defaults.allows("0:0:0:0:0:0:0:1"));
        assertTrue(defaults.allows("10.20.30.40"));
        assertTrue(defaults.allows("172.31.255.255"));
        assertTrue(defaults.allows("192.168.15.26"));
    }

    @Test
    public void otherAddressesAreRefused() {
        assertFalse(defaults.allows("203.0.113.9"));
        assertFalse("just outside 172.16.0.0/12", defaults.allows("172.32.0.1"));
        assertFalse(defaults.allows("192.169.0.1"));
        assertFalse(defaults.allows("2001:db8::1"));
    }

    @Test
    public void onlyIpLiteralsAreChecked() {
        assertFalse(defaults.allows(null));
        assertFalse(defaults.allows(""));
        assertFalse("host names are never resolved", defaults.allows("localhost"));
    }

    @Test
    public void prefixesThatAreNotMultipleOfEight() {
        AllowedNetworks networks = AllowedNetworks.parse("192.168.1.128/25");
        assertTrue(networks.allows("192.168.1.200"));
        assertFalse(networks.allows("192.168.1.127"));
    }

    @Test
    public void singleAddressAndEverything() {
        assertTrue(AllowedNetworks.parse("198.51.100.7").allows("198.51.100.7"));
        assertFalse(AllowedNetworks.parse("198.51.100.7").allows("198.51.100.8"));
        assertTrue(AllowedNetworks.parse("0.0.0.0/0").allows("203.0.113.9"));
        assertFalse("IPv4 networks do not match IPv6", AllowedNetworks.parse("0.0.0.0/0").allows("::1"));
    }

    @Test
    public void emptyListAllowsNothing() {
        assertTrue(AllowedNetworks.parse("").isEmpty());
        assertFalse(AllowedNetworks.parse(" , ").allows("127.0.0.1"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidPrefixFailsAtStartup() {
        AllowedNetworks.parse("10.0.0.0/33");
    }

    @Test(expected = IllegalArgumentException.class)
    public void hostNameIsNotANetwork() {
        AllowedNetworks.parse("localhost/8");
    }

    @Test(expected = IllegalArgumentException.class)
    public void garbageIsNotANetwork() {
        AllowedNetworks.parse("10.0.0.0/8/1");
    }
}
