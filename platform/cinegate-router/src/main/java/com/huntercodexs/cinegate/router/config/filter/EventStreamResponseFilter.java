package com.huntercodexs.cinegate.router.config.filter;

import com.netflix.util.Pair;
import com.netflix.zuul.ZuulFilter;
import com.netflix.zuul.context.RequestContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

import javax.servlet.http.HttpServletResponse;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

import static org.springframework.cloud.netflix.zuul.filters.support.FilterConstants.POST_TYPE;
import static org.springframework.cloud.netflix.zuul.filters.support.FilterConstants.SEND_RESPONSE_FILTER_ORDER;

/**
 * Server-Sent Events through the ROUTER (spec 038). Zuul's SendResponseFilter copies the response of the service
 * without flushing, so the events (e.g. the 7-byte pings of the Spring Boot Admin) stay in the servlet buffer and never
 * reach the browser. For a {@code text/event-stream} response this filter runs just before it, sends the headers at
 * once and flushes after every read; it then empties the context, so the SendResponseFilter has nothing left to send.
 * Every other response is left to the SendResponseFilter, unchanged.
 */
@Slf4j
@Configuration
public class EventStreamResponseFilter extends ZuulFilter {

    static final String EVENT_STREAM = "text/event-stream";
    private static final int BUFFER_SIZE = 1024;

    @Override
    public String filterType() {
        return POST_TYPE;
    }

    @Override
    public int filterOrder() {
        return SEND_RESPONSE_FILTER_ORDER - 1;
    }

    @Override
    public boolean shouldFilter() {
        RequestContext ctx = RequestContext.getCurrentContext();
        return ctx.getThrowable() == null
                && ctx.sendZuulResponse()
                && ctx.getResponseDataStream() != null
                && !ctx.getResponseGZipped()
                && isEventStream(ctx.getZuulResponseHeaders());
    }

    static boolean isEventStream(List<Pair<String, String>> headers) {
        if (headers == null) {
            return false;
        }
        for (Pair<String, String> header : headers) {
            if ("Content-Type".equalsIgnoreCase(header.first()) && header.second() != null
                    && header.second().toLowerCase().startsWith(EVENT_STREAM)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Object run() {
        RequestContext ctx = RequestContext.getCurrentContext();
        HttpServletResponse response = ctx.getResponse();
        InputStream upstream = ctx.getResponseDataStream();
        try {
            for (Pair<String, String> header : ctx.getZuulResponseHeaders()) {
                response.addHeader(header.first(), header.second());
            }
            /*commits the status and the headers before the first event*/
            response.flushBuffer();
            OutputStream out = response.getOutputStream();
            byte[] buffer = new byte[BUFFER_SIZE];
            int read;
            while ((read = upstream.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                out.flush();
            }
        } catch (IOException e) {
            /*the browser closed the stream (page left or reloaded) or the service ended it*/
            log.debug("Event stream ended: " + e.getMessage());
        } finally {
            close(upstream);
            Object zuulResponse = ctx.get("zuulResponse");
            if (zuulResponse instanceof Closeable) {
                close((Closeable) zuulResponse);
            }
            /*nothing left for the SendResponseFilter*/
            ctx.getZuulResponseHeaders().clear();
            ctx.setResponseDataStream(null);
        }
        return null;
    }

    private static void close(Closeable closeable) {
        try {
            closeable.close();
        } catch (IOException e) {
            log.debug("Error while closing the upstream event stream: " + e.getMessage());
        }
    }
}
