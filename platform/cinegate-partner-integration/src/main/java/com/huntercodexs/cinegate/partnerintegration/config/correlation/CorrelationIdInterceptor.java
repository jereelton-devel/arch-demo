package com.huntercodexs.cinegate.partnerintegration.config.correlation;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;

/**
 * Spec 040: every call to the platform carries the id of the current transaction (unless the caller already set one).
 * Only for calls to the platform: clients of third parties (e.g. ViaCEP) do not use it.
 */
public class CorrelationIdInterceptor implements ClientHttpRequestInterceptor {

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        String id = CorrelationId.current();
        if (id != null && !request.getHeaders().containsKey(CorrelationId.HEADER)) {
            request.getHeaders().set(CorrelationId.HEADER, id);
        }
        return execution.execute(request, body);
    }
}
