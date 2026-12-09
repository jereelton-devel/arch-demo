package com.huntercodexs.cinegate.partnerintegration.config.correlation;

import org.junit.After;
import org.junit.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.ClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestTemplate;

import javax.servlet.FilterChain;
import java.net.URI;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Spec 040: the id of the request in the MDC (received or new, cleaned at the end) and in the calls to the platform.
 */
public class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @After
    public void tearDown() {
        MDC.clear();
    }

    private String idDuring(MockHttpServletRequest request) throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        FilterChain chain = (req, res) -> seen.set(CorrelationId.current());
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        return seen.get();
    }

    @Test
    public void receivedIdIsUsedAndCleanedAtTheEnd() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/x");
        request.addHeader(CorrelationId.HEADER, "6B18966F0DAB4C155197CEBAAB63CD55");
        assertEquals("6b18966f0dab4c155197cebaab63cd55", idDuring(request));
        assertNull("the thread of the server is reused: no id left", CorrelationId.current());
    }

    @Test
    public void withoutOrWithAnInvalidIdANewOneIsUsed() throws Exception {
        assertTrue(idDuring(new MockHttpServletRequest("GET", "/x")).matches("^[0-9a-f]{32}$"));
        MockHttpServletRequest invalid = new MockHttpServletRequest("GET", "/x");
        invalid.addHeader(CorrelationId.HEADER, "not-an-id");
        String id = idDuring(invalid);
        assertTrue(id, id.matches("^[0-9a-f]{32}$"));
    }

    @Test
    public void callsToThePlatformCarryTheCurrentId() throws Exception {
        CorrelationIdInterceptor interceptor = new CorrelationIdInterceptor();
        AtomicReference<String> sent = new AtomicReference<>();
        RestTemplate restTemplate = new RestTemplate((URI uri, HttpMethod method) -> {
            MockClientHttpRequest request = new MockClientHttpRequest(method, uri) {
                @Override
                protected org.springframework.http.client.ClientHttpResponse executeInternal() {
                    sent.set(getHeaders().getFirst(CorrelationId.HEADER));
                    return new MockClientHttpResponse(new byte[0], HttpStatus.OK);
                }
            };
            return (ClientHttpRequest) request;
        });
        restTemplate.getInterceptors().add(interceptor);

        restTemplate.getForEntity("http://localhost/x", String.class);
        assertNull("no transaction, no header", sent.get());

        CorrelationId.set("eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee");
        restTemplate.getForEntity("http://localhost/x", String.class);
        assertEquals("eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee", sent.get());
    }

    @Test
    public void configRegistersTheFilterFirstAndTheInterceptorInTheBuilder() {
        CorrelationIdConfig config = new CorrelationIdConfig();
        assertTrue(config.correlationIdFilter().getOrder() < 0);
        RestTemplate restTemplate = new RestTemplate();
        config.correlationIdRestTemplateCustomizer().customize(restTemplate);
        assertTrue(restTemplate.getInterceptors().get(0) instanceof CorrelationIdInterceptor);
        assertFalse(restTemplate.getInterceptors().isEmpty());
    }
}
