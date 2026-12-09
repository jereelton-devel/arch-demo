package com.huntercodexs.cinegate.partnerintegration.config.correlation;

import org.slf4j.MDC;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Spec 040: id of a transaction across the platform (header X-Correlation-Id, MDC key correlationId in the logs).
 * Own mechanism, independent of any tracing library. Format: 32 lower case hex characters (a UUID v4 without the
 * hyphens). A UUID sent by a client is accepted and normalized.
 * Copied in every service (independent projects); keep the copies equal.
 */
public final class CorrelationId {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    private static final Pattern HEX_32 = Pattern.compile("^[0-9a-fA-F]{32}$");
    private static final Pattern UUID_FORMAT =
            Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    private CorrelationId() {
    }

    public static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * @return the normalized id (32 lower case hex) or null when the value is not a valid id
     */
    public static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (HEX_32.matcher(trimmed).matches()) {
            return trimmed.toLowerCase(Locale.ROOT);
        }
        if (UUID_FORMAT.matcher(trimmed).matches()) {
            return trimmed.replace("-", "").toLowerCase(Locale.ROOT);
        }
        return null;
    }

    /**
     * @return the id of the current transaction (MDC of this thread) or null
     */
    public static String current() {
        return MDC.get(MDC_KEY);
    }

    /**
     * Sets the id of this thread and returns the previous one (to be restored with {@link #restore(String)}).
     */
    public static String set(String id) {
        String previous = MDC.get(MDC_KEY);
        MDC.put(MDC_KEY, id);
        return previous;
    }

    public static void restore(String previous) {
        if (previous == null) {
            MDC.remove(MDC_KEY);
        } else {
            MDC.put(MDC_KEY, previous);
        }
    }

    /**
     * A task for another thread that keeps the id of the thread that created it (or gets a new one).
     */
    public static Runnable propagate(Runnable task) {
        String id = current() != null ? current() : newId();
        return () -> {
            String previous = set(id);
            try {
                task.run();
            } finally {
                restore(previous);
            }
        };
    }

    /**
     * Runs a task as a new transaction (e.g. a round of a scheduled job), with a new id.
     */
    public static void runAsNew(Runnable task) {
        String previous = set(newId());
        try {
            task.run();
        } finally {
            restore(previous);
        }
    }
}
