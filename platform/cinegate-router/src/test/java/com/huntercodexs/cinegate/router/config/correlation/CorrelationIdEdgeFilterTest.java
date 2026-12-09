package com.huntercodexs.cinegate.router.config.correlation;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.servlet.FilterChain;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Spec 040: the ROUTER accepts or creates the correlation id, forwards it to the services, writes it in every response
 * and logs one access line per request without secrets.
 */
public class CorrelationIdEdgeFilterTest {

    private final CorrelationIdEdgeFilter filter = new CorrelationIdEdgeFilter(true);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(CorrelationIdEdgeFilter.class);

    @Before
    public void setUp() {
        appender.start();
        logger.addAppender(appender);
    }

    @After
    public void tearDown() {
        logger.detachAppender(appender);
        MDC.clear();
    }

    private static final class Seen {
        String header;
        List<String> headerNames;
        String mdc;
    }

    private Seen run(MockHttpServletRequest request, MockHttpServletResponse response, int status) throws Exception {
        Seen seen = new Seen();
        FilterChain chain = (req, res) -> {
            HttpServletRequest forwarded = (HttpServletRequest) req;
            seen.header = forwarded.getHeader(CorrelationId.HEADER);
            seen.headerNames = Collections.list(forwarded.getHeaderNames());
            seen.mdc = CorrelationId.current();
            ((HttpServletResponse) res).setStatus(status);
        };
        filter.doFilter(request, response, chain);
        return seen;
    }

    @Test
    public void validIdOfTheClientIsKeptForwardedAndReturned() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/huntercodexs/api/v1/cinegate/orders");
        request.addHeader(CorrelationId.HEADER, "6b18966f-0dab-4c15-5197-CEBAAB63CD55");
        MockHttpServletResponse response = new MockHttpServletResponse();

        Seen seen = run(request, response, 200);

        assertEquals("6b18966f0dab4c155197cebaab63cd55", seen.header);
        assertEquals("6b18966f0dab4c155197cebaab63cd55", seen.mdc);
        assertEquals("6b18966f0dab4c155197cebaab63cd55", response.getHeader(CorrelationId.HEADER));
        assertEquals(1, seen.headerNames.stream().filter(CorrelationId.HEADER::equalsIgnoreCase).count());
        assertNull("cleaned at the end", CorrelationId.current());
    }

    @Test
    public void withoutIdANewOneIsForwardedAndReturned() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        Seen seen = run(new MockHttpServletRequest("GET", "/x"), response, 200);

        assertTrue(seen.header, seen.header.matches("^[0-9a-f]{32}$"));
        assertEquals(seen.header, response.getHeader(CorrelationId.HEADER));
        assertTrue(seen.headerNames.contains(CorrelationId.HEADER));
    }

    @Test
    public void invalidIdOfTheClientNeverGoesFurther() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/x");
        request.addHeader(CorrelationId.HEADER, "<script>");
        MockHttpServletResponse response = new MockHttpServletResponse();

        Seen seen = run(request, response, 200);

        assertNotEquals("<script>", seen.header);
        assertTrue(seen.header.matches("^[0-9a-f]{32}$"));
        assertEquals(seen.header, response.getHeader(CorrelationId.HEADER));
    }

    @Test
    public void refusedRequestsAlsoCarryTheId() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        run(new MockHttpServletRequest("GET", "/x"), response, 401);
        assertTrue(response.getHeader(CorrelationId.HEADER).matches("^[0-9a-f]{32}$"));
    }

    @Test
    public void oneAccessLineWithoutSecrets() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/huntercodexs/api/v1/cinegate/orders");
        request.setQueryString("cpf=12345678900");
        request.addHeader("Authorization", "Bearer secret-token-value");
        request.addHeader("Access-Code", "APP-WEB");
        request.setContent("{\"cpf\":\"12345678900\"}".getBytes());

        run(request, new MockHttpServletResponse(), 201);

        assertEquals(1, appender.list.size());
        ILoggingEvent line = appender.list.get(0);
        String message = line.getFormattedMessage();
        assertTrue(message, message.startsWith("POST /huntercodexs/api/v1/cinegate/orders 201 "));
        assertTrue(message, message.endsWith("access-code=APP-WEB"));
        assertFalse(message.contains("secret-token-value"));
        assertFalse(message.contains("12345678900"));
        assertTrue("the id is in the MDC of the line",
                line.getMDCPropertyMap().get(CorrelationId.MDC_KEY).matches("^[0-9a-f]{32}$"));
    }

    @Test
    public void accessCodeIsOnlyLoggedWhenItLooksLikeOne() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertEquals("-", CorrelationIdEdgeFilter.accessCodeOf(request));
        request.addHeader("Access-Code", "x\r\nforged line");
        assertEquals("invalid", CorrelationIdEdgeFilter.accessCodeOf(request));
    }

    @Test
    public void accessLogCanBeTurnedOff() throws Exception {
        AtomicReference<Integer> calls = new AtomicReference<>(0);
        new CorrelationIdEdgeFilter(false).doFilter(new MockHttpServletRequest("GET", "/x"),
                new MockHttpServletResponse(), (req, res) -> calls.set(calls.get() + 1));
        assertEquals(1, (int) calls.get());
        assertTrue(appender.list.isEmpty());
    }
}
