package com.huntercodexs.cinegate.partnersimulator.demo;

/**
 * How an injected fault behaves (spec 022).
 */
public enum FaultMode {
    /** Answers normally after delayMs (slow partner; above the platform read timeout it looks like a timeout). */
    DELAY,
    /** Answers the HTTP status (default 500) with errorCode 9012 (partner out of order). */
    ERROR,
    /** Business rejection of the operation (e.g. seat unavailable on RESERVE, reservation expired on CONFIRM). */
    REJECT
}
