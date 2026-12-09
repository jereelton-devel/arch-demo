package com.huntercodexs.cinegate.router.config.cors;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

import javax.servlet.*;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CORS for the browser frontends (spec 014). A servlet filter before Zuul: the preflight (OPTIONS with Origin and
 * Access-Control-Request-Method) is answered here, without the Access-Code (the browser does not send custom headers
 * in the preflight); the other requests from an allowed origin get the CORS headers and still go through the
 * AccessControlRouterFilter. An origin out of the list gets no CORS header (the browser blocks it).
 *
 * <p>The ROUTER is the only owner of the CORS policy: the Access-Control-* headers sent by the services (e.g. the
 * legacy {@code @CrossOrigin} of the POSTAL-CODE, "*") are dropped from the proxied response, otherwise the browser
 * gets two Access-Control-Allow-Origin values and refuses the response.
 */
@Slf4j
@Configuration
public class CorsFilter implements Filter {

    static final String ALLOWED_METHODS = "GET, POST, PUT, DELETE, PATCH, OPTIONS";
    static final String ALLOWED_HEADERS = "Authorization, Access-Code, Content-Type, Idempotency-Key, X-Correlation-Id";
    static final String MAX_AGE = "1800";
    /*response headers the browser may read (spec 036: pagination of the order list; spec 040: correlation id)*/
    static final String EXPOSED_HEADERS = "X-Total-Count, X-Page, X-Correlation-Id";

    private final Set<String> allowedOrigins;

    public CorsFilter(@Value("${router.cors.allowed-origins:http://localhost:4200}") String allowedOrigins) {
        this.allowedOrigins = allowedOrigins == null ? Collections.emptySet()
                : Arrays.stream(allowedOrigins.split(",")).map(String::trim).filter(origin -> !origin.isEmpty())
                .collect(Collectors.toSet());
    }

    @Bean
    public FilterRegistrationBean<CorsFilter> corsFilterRegistration() {
        FilterRegistrationBean<CorsFilter> registration = new FilterRegistrationBean<>(this);
        /*right after the correlation id filter (spec 040), so a preflight also carries the id*/
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        registration.addUrlPatterns("/*");
        return registration;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null) {
            chain.doFilter(req, res);
            return;
        }
        boolean allowed = allowedOrigins.contains(origin);
        if (allowed) {
            response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin);
            response.addHeader(HttpHeaders.VARY, HttpHeaders.ORIGIN);
        }
        if (isPreflight(request)) {
            if (allowed) {
                response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, ALLOWED_METHODS);
                response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, ALLOWED_HEADERS);
                response.setHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE, MAX_AGE);
                response.setStatus(HttpServletResponse.SC_OK);
            } else {
                log.info("CORS preflight refused for origin " + origin);
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            }
            return;
        }
        if (allowed) {
            response.setHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, EXPOSED_HEADERS);
        }
        chain.doFilter(req, new RouterOwnedCors(response));
    }

    static boolean isCorsHeader(String name) {
        return name != null && name.regionMatches(true, 0, "Access-Control-", 0, "Access-Control-".length());
    }

    /**
     * Response seen by Zuul and the services: their CORS headers are ignored (the ones above are already set) and a
     * Vary of theirs is added to ours, not put in its place.
     */
    static final class RouterOwnedCors extends HttpServletResponseWrapper {

        RouterOwnedCors(HttpServletResponse response) {
            super(response);
        }

        @Override
        public void setHeader(String name, String value) {
            if (HttpHeaders.VARY.equalsIgnoreCase(name)) {
                /*keeps the Vary: Origin set above*/
                super.addHeader(name, value);
            } else if (!isCorsHeader(name)) {
                super.setHeader(name, value);
            }
        }

        @Override
        public void addHeader(String name, String value) {
            if (!isCorsHeader(name)) {
                super.addHeader(name, value);
            }
        }
    }

    static boolean isPreflight(HttpServletRequest request) {
        return HttpMethod.OPTIONS.matches(request.getMethod())
                && request.getHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD) != null;
    }

    @Override
    public void init(FilterConfig filterConfig) {
        // nothing to initialize
    }

    @Override
    public void destroy() {
        // nothing to release
    }
}
