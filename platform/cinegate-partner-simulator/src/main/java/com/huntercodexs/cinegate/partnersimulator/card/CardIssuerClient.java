package com.huntercodexs.cinegate.partnersimulator.card;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.event.WebhookSigner;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The cinema as a merchant of the debit card (spec 043): finds the bank of the card by its BIN
 * (partner.card.issuers = "bin=baseUrl,...") and asks that bank, signed with the merchant secret of the cinema
 * (partner.card.merchants = "tenant:secret,..."; the merchant id is the tenant code), the authorization or the refund.
 * A third party: no correlation-id interceptor. The card data goes only to the bank, never to a log.
 */
@Slf4j
@Component
public class CardIssuerClient {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final Map<String, String> issuers;
    private final Map<String, String> secrets;
    private final RestTemplate restTemplate;
    private final Clock clock;

    @Autowired
    public CardIssuerClient(@Value("${partner.card.issuers:}") String issuers,
                            @Value("${partner.card.merchants:}") String merchants,
                            @Value("${partner.card.timeout-ms:5000}") long timeoutMs,
                            Clock clock) {
        this(issuers, merchants, new RestTemplateBuilder()
                .setConnectTimeout((int) timeoutMs).setReadTimeout((int) timeoutMs).build(), clock);
    }

    public CardIssuerClient(String issuers, String merchants, RestTemplate restTemplate, Clock clock) {
        this.issuers = pairs(issuers, "=");
        this.secrets = pairs(merchants, ":");
        this.restTemplate = restTemplate;
        this.clock = clock;
    }

    static Map<String, String> pairs(String value, String separator) {
        Map<String, String> parsed = new LinkedHashMap<>();
        if (value == null) {
            return parsed;
        }
        for (String item : value.split(",")) {
            int at = item.indexOf(separator);
            if (at > 0 && at < item.trim().length()) {
                String key = item.substring(0, at).trim();
                String rest = item.substring(at + separator.length()).trim();
                if (!key.isEmpty() && !rest.isEmpty()) {
                    parsed.put(key, rest);
                }
            }
        }
        return parsed;
    }

    /** BIN (first 6 digits) of a card number accepted for debit, if a bank is known for it. */
    public Optional<String> issuerOf(String digits) {
        if (digits == null || digits.length() < 6) {
            return Optional.empty();
        }
        String bin = digits.substring(0, 6);
        return issuers.containsKey(bin) ? Optional.of(bin) : Optional.empty();
    }

    /** Asks the debit; declines come back as a result, the bank not answering as 9026. */
    public DebitResult authorize(String bin, String tenant, String reference, String holder, String number,
                                 String expiry, String cvv, BigDecimal amount, String description) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("merchantReference", reference);
        body.put("number", number);
        body.put("expiry", expiry);
        body.put("cvv", cvv);
        body.put("holder", holder);
        body.put("amount", amount);
        body.put("description", description);
        try {
            JsonNode answer = call(bin, tenant, "/card/authorizations", JSON.writeValueAsBytes(body));
            return DebitResult.approved(answer.path("authorizationCode").asText());
        } catch (HttpStatusCodeException e) {
            if (e.getRawStatusCode() == 422) {
                return DebitResult.declined(reasonOf(e.getResponseBodyAsString()));
            }
            throw unavailable(bin, e.getRawStatusCode());
        } catch (RestClientException | java.io.IOException e) {
            throw unavailable(bin, e.getClass().getSimpleName());
        }
    }

    /** Gives the money of a debit back; repeating it is harmless. The bank not answering -> 9026. */
    public void refund(String bin, String tenant, String authorizationCode) {
        try {
            call(bin, tenant, "/card/authorizations/" + authorizationCode + "/refunds", new byte[0]);
        } catch (HttpStatusCodeException e) {
            throw unavailable(bin, e.getRawStatusCode());
        } catch (RestClientException | java.io.IOException e) {
            throw unavailable(bin, e.getClass().getSimpleName());
        }
    }

    private JsonNode call(String bin, String tenant, String path, byte[] body) throws java.io.IOException {
        String base = issuers.get(bin);
        String secret = secrets.get(tenant);
        if (base == null || secret == null) {
            log.warn("Debit card: no bank for BIN " + bin + " or no merchant secret for " + tenant);
            throw new ApiException(ApiError.CARD_ISSUER_UNAVAILABLE);
        }
        String timestamp = String.valueOf(clock.instant().getEpochSecond());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Merchant-Id", tenant);
        headers.set("X-Timestamp", timestamp);
        headers.set("X-Signature", WebhookSigner.sign(secret, timestamp, body));
        String answer = restTemplate.exchange(base + path, HttpMethod.POST, new HttpEntity<>(body, headers),
                String.class).getBody();
        return JSON.readTree(answer == null ? "{}" : answer);
    }

    /*bank error code -> reason shown by the checkout*/
    static String reasonOf(String body) {
        int code;
        try {
            code = JSON.readTree(body.getBytes(StandardCharsets.UTF_8)).path("errorCode").asInt();
        } catch (java.io.IOException | RuntimeException e) {
            return "DECLINED";
        }
        switch (code) {
            case 14021:
                return "INVALID_CARD";
            case 14022:
                return "CARD_BLOCKED";
            case 14023:
                return "CARD_EXPIRED";
            case 14024:
                return "WRONG_CVV";
            case 14013:
                return "INSUFFICIENT_BALANCE";
            case 14002:
                return "ACCOUNT_LOCKED";
            default:
                return "DECLINED";
        }
    }

    private static ApiException unavailable(String bin, Object detail) {
        log.warn("Debit card: the bank of BIN " + bin + " did not answer (" + detail + ")");
        return new ApiException(ApiError.CARD_ISSUER_UNAVAILABLE);
    }
}
