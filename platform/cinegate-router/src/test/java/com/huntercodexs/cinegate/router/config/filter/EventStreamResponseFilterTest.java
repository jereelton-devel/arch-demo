package com.huntercodexs.cinegate.router.config.filter;

import com.netflix.zuul.context.RequestContext;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.cloud.netflix.zuul.filters.post.SendResponseFilter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.servlet.ServletOutputStream;
import javax.servlet.WriteListener;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Spec 038: Server-Sent Events go through the ROUTER as they arrive (headers at once, flush after every read);
 * any other response is left to Zuul's SendResponseFilter.
 */
public class EventStreamResponseFilterTest {

    private final EventStreamResponseFilter filter = new EventStreamResponseFilter();
    private BufferedResponse response;
    private RequestContext ctx;

    @Before
    public void setUp() {
        ctx = RequestContext.getCurrentContext();
        ctx.clear();
        response = new BufferedResponse();
        ctx.setRequest(new MockHttpServletRequest("GET", "/admin/applications"));
        ctx.setResponse(response);
        ctx.setResponseStatusCode(200);
        /*set by the routing filter from the Content-Encoding of the service (Zuul's default is true)*/
        ctx.setResponseGZipped(false);
    }

    @After
    public void tearDown() {
        RequestContext.getCurrentContext().clear();
    }

    @Test
    public void runsJustBeforeTheSendResponseFilter() {
        assertEquals("post", filter.filterType());
        assertEquals(new SendResponseFilter().filterOrder() - 1, filter.filterOrder());
    }

    @Test
    public void onlyEventStreamResponses() {
        ctx.addZuulResponseHeader("Content-Type", "text/event-stream;charset=UTF-8");
        ctx.setResponseDataStream(new ByteArrayInputStream(new byte[0]));
        assertTrue(filter.shouldFilter());

        ctx.getZuulResponseHeaders().clear();
        ctx.addZuulResponseHeader("Content-Type", "application/json");
        assertFalse(filter.shouldFilter());

        ctx.getZuulResponseHeaders().clear();
        assertFalse(filter.shouldFilter());
    }

    @Test
    public void notWhenThereIsNothingToStream() {
        ctx.addZuulResponseHeader("Content-Type", "text/event-stream");
        assertFalse(filter.shouldFilter());

        ctx.setResponseDataStream(new ByteArrayInputStream(new byte[0]));
        ctx.setSendZuulResponse(false);
        assertFalse(filter.shouldFilter());

        ctx.setSendZuulResponse(true);
        ctx.setThrowable(new RuntimeException("routing failed"));
        assertFalse(filter.shouldFilter());

        ctx.remove("throwable");
        ctx.setResponseGZipped(true);
        assertFalse(filter.shouldFilter());
    }

    /*The bug of spec 038: each event must reach the browser before the service sends the next one*/
    @Test
    public void eachEventIsFlushedBeforeTheNextRead() {
        List<String> seenBeforeEachRead = new ArrayList<>();
        InputStream events = new ChunkedStream(seenBeforeEachRead, ":ping\n\n", "data:{\"name\":\"CINEGATE-USERS\"}\n\n");
        ctx.addZuulResponseHeader("Content-Type", "text/event-stream;charset=UTF-8");
        ctx.setResponseDataStream(events);

        filter.run();

        assertEquals(3, seenBeforeEachRead.size());
        assertEquals("headers committed before the first event", "committed:", seenBeforeEachRead.get(0));
        assertEquals("committed::ping\n\n", seenBeforeEachRead.get(1));
        assertEquals("committed::ping\n\ndata:{\"name\":\"CINEGATE-USERS\"}\n\n", seenBeforeEachRead.get(2));
        assertEquals("text/event-stream;charset=UTF-8", response.getHeader("Content-Type"));
        assertTrue(((ChunkedStream) events).closed);
    }

    @Test
    public void leavesNothingForTheSendResponseFilter() {
        ctx.addZuulResponseHeader("Content-Type", "text/event-stream");
        ctx.setResponseDataStream(new ByteArrayInputStream(":ping\n\n".getBytes(StandardCharsets.UTF_8)));

        filter.run();

        assertNull(ctx.getResponseDataStream());
        assertTrue(ctx.getZuulResponseHeaders().isEmpty());
        assertFalse(new SendResponseFilter().shouldFilter());
    }

    @Test
    public void browserClosingTheStreamIsNotAnError() {
        ctx.addZuulResponseHeader("Content-Type", "text/event-stream");
        ChunkedStream broken = new ChunkedStream(new ArrayList<>(), ":ping\n\n") {
            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                throw new IOException("Broken pipe");
            }
        };
        ctx.setResponseDataStream(broken);

        filter.run();

        assertTrue(broken.closed);
        assertNull(ctx.getResponseDataStream());
    }

    /*One chunk per read; before each read records what the client has already received (and if it was committed)*/
    private class ChunkedStream extends InputStream {
        private final List<String> seen;
        private final String[] chunks;
        private int next;
        boolean closed;

        ChunkedStream(List<String> seen, String... chunks) {
            this.seen = seen;
            this.chunks = chunks;
        }

        @Override
        public int read() {
            throw new UnsupportedOperationException();
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            seen.add((response.isCommitted() ? "committed:" : "open:") + response.delivered());
            if (next == chunks.length) {
                return -1;
            }
            byte[] chunk = chunks[next++].getBytes(StandardCharsets.UTF_8);
            System.arraycopy(chunk, 0, b, off, chunk.length);
            return chunk.length;
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    /*Like the servlet container: what is written stays in a buffer and only reaches the client on flush*/
    private static class BufferedResponse extends MockHttpServletResponse {
        private final ByteArrayOutputStream pending = new ByteArrayOutputStream();
        private final ByteArrayOutputStream client = new ByteArrayOutputStream();
        private final ServletOutputStream out = new ServletOutputStream() {
            @Override
            public void write(int b) {
                pending.write(b);
            }

            @Override
            public void flush() throws IOException {
                pending.writeTo(client);
                pending.reset();
                setCommitted(true);
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener listener) {
                // not used
            }
        };

        @Override
        public ServletOutputStream getOutputStream() {
            return out;
        }

        @Override
        public void flushBuffer() {
            setCommitted(true);
        }

        String delivered() {
            return new String(client.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
