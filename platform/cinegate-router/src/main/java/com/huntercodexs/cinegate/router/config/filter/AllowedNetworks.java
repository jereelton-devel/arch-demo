package com.huntercodexs.cinegate.router.config.filter;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Spec 039 (R6): list of networks in CIDR notation (IPv4 and IPv6), e.g. "127.0.0.0/8,::1/128,192.168.0.0/16".
 * Only IP literals are accepted (no host names, so no DNS lookup); an invalid entry fails at startup.
 */
public final class AllowedNetworks {

    /*digits, hex, dots and colons only: an IP literal, never a host name*/
    private static final Pattern IP_LITERAL = Pattern.compile("^[0-9A-Fa-f.:]+$");

    private final List<Network> networks;

    private AllowedNetworks(List<Network> networks) {
        this.networks = Collections.unmodifiableList(networks);
    }

    public static AllowedNetworks parse(String value) {
        List<Network> networks = new ArrayList<>();
        if (value != null) {
            for (String entry : value.split(",")) {
                String cidr = entry.trim();
                if (!cidr.isEmpty()) {
                    networks.add(Network.parse(cidr));
                }
            }
        }
        return new AllowedNetworks(networks);
    }

    public boolean isEmpty() {
        return networks.isEmpty();
    }

    /**
     * @param address the IP of the connection (request.getRemoteAddr()); anything that is not an IP literal is refused
     */
    public boolean allows(String address) {
        byte[] bytes = literal(address);
        if (bytes == null) {
            return false;
        }
        for (Network network : networks) {
            if (network.contains(bytes)) {
                return true;
            }
        }
        return false;
    }

    private static byte[] literal(String address) {
        if (address == null || !IP_LITERAL.matcher(address).matches()) {
            return null;
        }
        try {
            return InetAddress.getByName(address).getAddress();
        } catch (UnknownHostException e) {
            return null;
        }
    }

    private static final class Network {
        private final byte[] base;
        private final int prefix;

        private Network(byte[] base, int prefix) {
            this.base = base;
            this.prefix = prefix;
        }

        static Network parse(String cidr) {
            String[] parts = cidr.split("/", -1);
            byte[] base = parts.length <= 2 ? literal(parts[0]) : null;
            if (base == null) {
                throw new IllegalArgumentException("invalid network: " + cidr);
            }
            int prefix = base.length * 8;
            if (parts.length == 2) {
                try {
                    prefix = Integer.parseInt(parts[1]);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("invalid network: " + cidr);
                }
                if (prefix < 0 || prefix > base.length * 8) {
                    throw new IllegalArgumentException("invalid network: " + cidr);
                }
            }
            return new Network(base, prefix);
        }

        boolean contains(byte[] address) {
            if (address.length != base.length) {
                return false;
            }
            int full = prefix / 8;
            for (int i = 0; i < full; i++) {
                if (address[i] != base[i]) {
                    return false;
                }
            }
            int rest = prefix % 8;
            if (rest == 0) {
                return true;
            }
            int mask = (0xFF << (8 - rest)) & 0xFF;
            return (address[full] & mask) == (base[full] & mask);
        }
    }
}
