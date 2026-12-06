package com.huntercodexs.cinegate.authorizator.customer.model;

import java.util.UUID;

/**
 * Public id of a record (spec 025): a random UUID that is the only id leaving the database of the service (routes,
 * responses, references kept by other services). The AUTO_INCREMENT id stays internal (primary and foreign keys).
 */
public final class PublicId {

    /** Lowercase UUID, for path variables ({@code "/{id:" + PATTERN + "}"}). */
    public static final String PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    private PublicId() {
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    public static boolean isValid(String value) {
        return value != null && value.matches(PATTERN);
    }
}
