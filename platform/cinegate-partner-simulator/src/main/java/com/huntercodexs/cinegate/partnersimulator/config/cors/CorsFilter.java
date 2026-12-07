package com.huntercodexs.cinegate.partnersimulator.config.cors;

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
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CORS for the partner's own web app (Cine Demo, spec 034), which calls this simulator from another origin. Same
 * rules as the CorsFilter of the ROUTER: the preflight is answered here, before the X-Api-Key check (the browser does
 * not send custom headers in the preflight); an origin out of partner.cors.allowed-origins gets no CORS header (the
 * browser blocks it) and its preflight is refused (403). The platform calls the simulator server to server (no
 * Origin), so nothing changes for it.
 */
@Slf4j
@Configuration
public class CorsFilter implements Filter {

    static final String ALLOWED_METHODS = "GET, POST, PUT, DELETE, OPTIONS";
    static final String ALLOWED_HEADERS = "X-Api-Key, Content-Type, X-Back-Office";
    static final String MAX_AGE = "1800";

    private final Set<String> allowedOrigins;

    public CorsFilter(@Value("${partner.cors.allowed-origins:http://localhost:4300}") String allowedOrigins) {
        this.allowedOrigins = allowedOrigins == null ? Collections.emptySet()
                : Arrays.stream(allowedOrigins.split(",")).map(String::trim).filter(origin -> !origin.isEmpty())
                .collect(Collectors.toSet());
    }

    @Bean
    public FilterRegistrationBean<CorsFilter> corsFilterRegistration() {
        FilterRegistrationBean<CorsFilter> registration = new FilterRegistrationBean<>(this);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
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
        chain.doFilter(req, res);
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
