package com.huntercodexs.cinegate.partnerintegration.config.correlation;

import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Spec 040: the id of the request (X-Correlation-Id sent by the ROUTER or by another service) or a new one, in the MDC
 * of the logs while the request runs; cleaned at the end (the threads of the server are reused).
 */
public class CorrelationIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String id = CorrelationId.normalize(request.getHeader(CorrelationId.HEADER));
        String previous = CorrelationId.set(id != null ? id : CorrelationId.newId());
        try {
            chain.doFilter(request, response);
        } finally {
            CorrelationId.restore(previous);
        }
    }
}
