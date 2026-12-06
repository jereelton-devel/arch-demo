package com.huntercodexs.cinegate.partnersimulator.demo;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.handler.HandlerInterceptorAdapter;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Optional;

/**
 * Applies the injected faults (spec 022) to the operations the platform calls. Runs after the X-Api-Key check.
 */
@Slf4j
@Component
public class FaultInterceptor extends HandlerInterceptorAdapter {

    private final FaultRegistry registry;
    private final String apiPrefix;

    public FaultInterceptor(FaultRegistry registry, @Value("${api.prefix}") String apiPrefix) {
        this.registry = registry;
        this.apiPrefix = apiPrefix;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String uri = request.getRequestURI().substring(request.getContextPath().length());
        if (!uri.startsWith(apiPrefix)) {
            return true;
        }
        FaultOperation operation = FaultOperation.of(request.getMethod(), uri.substring(apiPrefix.length()));
        if (operation == null) {
            return true;
        }
        Optional<Fault> fault = registry.take(operation);
        if (!fault.isPresent()) {
            return true;
        }
        Fault applied = fault.get();
        log.info("Injected fault on " + operation + ": " + applied.mode());
        switch (applied.mode()) {
            case DELAY:
                pause(applied.delayMs());
                return true;
            case ERROR:
                throw new ApiException(ApiError.INJECTED_FAULT, applied.status(),
                        ApiError.INJECTED_FAULT.getMessage() + " [" + operation + "]");
            default:
                throw new ApiException(operation.rejection(),
                        operation.rejection().getMessage() + " [injected on " + operation + "]");
        }
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
