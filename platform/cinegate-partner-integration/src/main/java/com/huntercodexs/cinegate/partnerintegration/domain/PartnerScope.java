package com.huntercodexs.cinegate.partnerintegration.domain;

import lombok.EqualsAndHashCode;

import java.util.regex.Pattern;

/**
 * Who is calling, as told by the CINEGATE-ROUTER (header {@value #HEADER}, derived from the Access-Code; the router
 * rejects requests that bring this header themselves):
 * <ul>
 *   <li>no header: a platform service or operator, any partner;</li>
 *   <li>header with a partner code: that partner, only its own data and read only (reservations are made by the
 *   platform sales services).</li>
 * </ul>
 */
@EqualsAndHashCode
public final class PartnerScope {

    public static final String HEADER = "X-Partner-Code";
    private static final Pattern CODE = Pattern.compile("[A-Z0-9-]{2,40}");
    private static final PartnerScope PLATFORM = new PartnerScope(null);

    private final String partnerCode;

    private PartnerScope(String partnerCode) {
        this.partnerCode = partnerCode;
    }

    public static PartnerScope platform() {
        return PLATFORM;
    }

    public static PartnerScope fromHeader(String header) {
        if (header == null) {
            return PLATFORM;
        }
        if (!CODE.matcher(header).matches()) {
            throw new IllegalArgumentException("invalid " + HEADER);
        }
        return new PartnerScope(header);
    }

    public boolean isPartner() {
        return partnerCode != null;
    }

    public String partnerCode() {
        return partnerCode;
    }

    public boolean allows(String code) {
        return partnerCode == null || partnerCode.equals(code);
    }

    public boolean canReserve() {
        return partnerCode == null;
    }

    @Override
    public String toString() {
        return partnerCode == null ? "PLATFORM" : "PARTNER " + partnerCode;
    }
}
