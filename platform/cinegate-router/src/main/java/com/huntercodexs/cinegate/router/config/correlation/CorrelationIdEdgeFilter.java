package com.huntercodexs.cinegate.router.config.correlation;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

/**
 * Spec 040: the ROUTER is the edge of the correlation id.
 * <ul>
 *     <li>accepts the X-Correlation-Id of the client when valid (32 hex or a UUID, normalized), otherwise a new one;</li>
 *     <li>forwards the normalized id to the service (the request seen by Zuul carries it; an invalid one sent by the
 *     client never goes further);</li>
 *     <li>writes the id in every response before anything else runs (forwarded, refused by the router, Zuul errors,
 *     CORS preflight, /admin);</li>
 *     <li>one access line per request at the end (method, path without query string, status, duration, Access-Code;
 *     never the token, the body or personal data), with the id in the prefix of the log.</li>
 * </ul>
 */
@Slf4j
public class CorrelationIdEdgeFilter extends OncePerRequestFilter {

    private static final String ACCESS_CODE = "Access-Code";

    private final boolean accessLogEnabled;

    public CorrelationIdEdgeFilter(boolean accessLogEnabled) {
        this.accessLogEnabled = accessLogEnabled;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String received = request.getHeader(CorrelationId.HEADER);
        String id = CorrelationId.normalize(received);
        if (id == null) {
            if (received != null) {
                log.debug("Invalid X-Correlation-Id from the client replaced by a new one");
            }
            id = CorrelationId.newId();
        }
        String previous = CorrelationId.set(id);
        response.setHeader(CorrelationId.HEADER, id);
        long start = System.nanoTime();
        try {
            chain.doFilter(new WithCorrelationId(request, id), response);
        } finally {
            if (accessLogEnabled) {
                log.info("{} {} {} {}ms access-code={}", request.getMethod(), request.getRequestURI(),
                        response.getStatus(), (System.nanoTime() - start) / 1_000_000,
                        accessCodeOf(request));
            }
            CorrelationId.restore(previous);
        }
    }

    /*the Access-Code identifies the client (not a secret); anything unexpected is not logged as it came*/
    static String accessCodeOf(HttpServletRequest request) {
        String accessCode = request.getHeader(ACCESS_CODE);
        if (accessCode == null) {
            return "-";
        }
        return accessCode.matches("^[A-Za-z0-9_-]{1,64}$") ? accessCode : "invalid";
    }

    /**
     * The request with the X-Correlation-Id replaced by the id of the transaction (Zuul copies the headers of this
     * request to the service).
     */
    static final class WithCorrelationId extends HttpServletRequestWrapper {

        private final String id;

        WithCorrelationId(HttpServletRequest request, String id) {
            super(request);
            this.id = id;
        }

        private static boolean isCorrelation(String name) {
            return CorrelationId.HEADER.equalsIgnoreCase(name);
        }

        @Override
        public String getHeader(String name) {
            return isCorrelation(name) ? id : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return isCorrelation(name) ? Collections.enumeration(Collections.singletonList(id)) : super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            List<String> names = new ArrayList<>();
            Enumeration<String> original = super.getHeaderNames();
            while (original != null && original.hasMoreElements()) {
                String name = original.nextElement();
                if (!isCorrelation(name)) {
                    names.add(name);
                }
            }
            names.add(CorrelationId.HEADER);
            return Collections.enumeration(names);
        }
    }
}
