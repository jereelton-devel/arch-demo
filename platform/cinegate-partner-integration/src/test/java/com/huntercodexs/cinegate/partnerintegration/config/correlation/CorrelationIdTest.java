package com.huntercodexs.cinegate.partnerintegration.config.correlation;

import org.junit.After;
import org.junit.Test;
import org.slf4j.MDC;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Spec 040: format of the correlation id and its life in the MDC (threads and jobs).
 */
public class CorrelationIdTest {

    @After
    public void tearDown() {
        MDC.clear();
    }

    @Test
    public void newIdIs32LowerCaseHex() {
        String id = CorrelationId.newId();
        assertTrue(id, id.matches("^[0-9a-f]{32}$"));
        assertNotEquals(id, CorrelationId.newId());
    }

    @Test
    public void validIdsAreNormalized() {
        assertEquals("6b18966f0dab4c155197cebaab63cd55", CorrelationId.normalize("6B18966F0DAB4C155197CEBAAB63CD55"));
        assertEquals("6b18966f0dab4c155197cebaab63cd55",
                CorrelationId.normalize(" 6b18966f-0dab-4c15-5197-cebaab63cd55 "));
    }

    @Test
    public void invalidIdsAreRefused() {
        assertNull(CorrelationId.normalize(null));
        assertNull(CorrelationId.normalize(""));
        assertNull(CorrelationId.normalize("abc"));
        assertNull(CorrelationId.normalize("6b18966f0dab4c155197cebaab63cd5"));
        assertNull(CorrelationId.normalize("6b18966f0dab4c155197cebaab63cd5z"));
        assertNull(CorrelationId.normalize("6b18966f0dab4c155197cebaab63cd55\r\nX-Injected: 1"));
        assertNull(CorrelationId.normalize("6b18966f0dab4c155197cebaab63cd55,6b18966f0dab4c155197cebaab63cd56"));
    }

    @Test
    public void setAndRestoreKeepThePreviousId() {
        assertNull(CorrelationId.set("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"));
        String previous = CorrelationId.set("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb");
        assertEquals("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", previous);
        CorrelationId.restore(previous);
        assertEquals("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", CorrelationId.current());
        CorrelationId.restore(null);
        assertNull(CorrelationId.current());
    }

    @Test
    public void propagatedTaskRunsWithTheIdOfItsCreator() throws Exception {
        CorrelationId.set("cccccccccccccccccccccccccccccccc");
        AtomicReference<String> seen = new AtomicReference<>();
        Thread thread = new Thread(CorrelationId.propagate(() -> seen.set(CorrelationId.current())));
        thread.start();
        thread.join();
        assertEquals("cccccccccccccccccccccccccccccccc", seen.get());
    }

    @Test
    public void propagatedTaskWithoutIdGetsANewOne() {
        AtomicReference<String> seen = new AtomicReference<>();
        CorrelationId.propagate(() -> seen.set(CorrelationId.current())).run();
        assertTrue(seen.get().matches("^[0-9a-f]{32}$"));
        assertNull("cleaned after the task", CorrelationId.current());
    }

    @Test
    public void runAsNewUsesANewIdAndRestoresThePrevious() {
        CorrelationId.set("dddddddddddddddddddddddddddddddd");
        AtomicReference<String> seen = new AtomicReference<>();
        CorrelationId.runAsNew(() -> seen.set(CorrelationId.current()));
        assertNotEquals("dddddddddddddddddddddddddddddddd", seen.get());
        assertTrue(seen.get().matches("^[0-9a-f]{32}$"));
        assertEquals("dddddddddddddddddddddddddddddddd", CorrelationId.current());
    }
}
