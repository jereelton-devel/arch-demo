package com.huntercodexs.banksimulator.pix;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huntercodexs.banksimulator.config.error.ApiError;
import com.huntercodexs.banksimulator.config.error.ApiException;
import com.huntercodexs.banksimulator.database.model.EntryEntity;
import com.huntercodexs.banksimulator.domain.Amounts;
import com.huntercodexs.banksimulator.domain.ReturnReason;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The bank talking to the receiver of a PIX (spec 042, the cinema): the receiver is found by the prefix of the code
 * (bank.pix.receivers, the role of the DICT / payload URL of the real PIX), the charge is looked up before the payment
 * and the receiver is told after the debit, with a signed notice. The receiver is a third party: no correlation id
 * interceptor of the CineGate services here.
 */
@Slf4j
@Component
public class ReceiverClient {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final Map<String, String> receivers;
    private final String secret;
    private final String payerBank;
    private final Clock clock;
    RestTemplate rest;

    public ReceiverClient(@Value("${bank.pix.receivers:}") String receivers,
                          @Value("${bank.pix.receiver-secret:bank-demo-pix-secret-0001}") String secret,
                          @Value("${bank.pix.payer-bank:Banco Demo}") String payerBank,
                          @Value("${bank.pix.connect-timeout-ms:2000}") int connectTimeout,
                          @Value("${bank.pix.read-timeout-ms:5000}") int readTimeout,
                          Clock clock) {
        this.receivers = parse(receivers);
        this.secret = secret;
        this.payerBank = payerBank;
        this.clock = clock;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.rest = new RestTemplate(factory);
    }

    /** "PIX-PARTNER-SIM=http://host/base,OTHER=..." -> prefix -> base URL. */
    static Map<String, String> parse(String receivers) {
        if (receivers == null || receivers.trim().isEmpty()) {
            return new LinkedHashMap<>();
        }
        return Arrays.stream(receivers.split(","))
                .map(String::trim)
                .filter(item -> item.contains("="))
                .collect(Collectors.toMap(item -> item.substring(0, item.indexOf('=')).trim(),
                        item -> item.substring(item.indexOf('=') + 1).trim().replaceAll("/+$", ""),
                        (a, b) -> b, LinkedHashMap::new));
    }

    /** Base URL of the receiver of a code (14010 when no receiver is known for it). */
    String baseOf(String pixCode) {
        String code = pixCode == null ? "" : pixCode.trim();
        int bar = code.indexOf('|');
        String base = bar > 0 ? receivers.get(code.substring(0, bar)) : null;
        if (base == null) {
            throw new ApiException(ApiError.UNKNOWN_PIX_CODE);
        }
        return base;
    }

    /** The charge of the code at the receiver: 14010 unknown, 14012 no answer. */
    public ReceiverCharge lookup(String pixCode) {
        /*a URI (not a String): the "|" of the code is encoded once*/
        URI url = UriComponentsBuilder.fromHttpUrl(baseOf(pixCode) + "/checkout/pix")
                .queryParam("code", pixCode.trim()).build().encode().toUri();
        try {
            JsonNode charge = JSON.readTree(rest.getForObject(url, String.class));
            return new ReceiverCharge(text(charge, "partnerName"), amountOf(charge), text(charge, "status"),
                    time(charge, "expiresAt"), text(charge, "movieTitle"));
        } catch (HttpStatusCodeException e) {
            if (e.getStatusCode().is4xxClientError()) {
                throw new ApiException(ApiError.UNKNOWN_PIX_CODE);
            }
            log.warn("PIX lookup: receiver answered " + e.getStatusCode());
            throw new ApiException(ApiError.RECEIVER_UNAVAILABLE);
        } catch (RestClientException | java.io.IOException e) {
            log.warn("PIX lookup: receiver unavailable (" + e.getMessage() + ")");
            throw new ApiException(ApiError.RECEIVER_UNAVAILABLE);
        }
    }

    /** Tells the receiver that the PIX was paid (signed notice). Never throws: the caller decides by the result. */
    public NoticeResult notice(EntryEntity entry) {
        String base;
        try {
            base = baseOf(entry.getPixCode());
        } catch (ApiException e) {
            return NoticeResult.refused(ReturnReason.UNKNOWN_CODE);
        }
        Map<String, Object> notice = new LinkedHashMap<>();
        notice.put("endToEndId", entry.getEndToEndId());
        notice.put("pixCode", entry.getPixCode());
        notice.put("amount", entry.getAmount());
        notice.put("paidAt", entry.getCreatedAt().toString());
        notice.put("payerBank", payerBank);
        try {
            byte[] body = JSON.writeValueAsBytes(notice);
            String timestamp = String.valueOf(clock.instant().getEpochSecond());
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set(NoticeSigner.TIMESTAMP_HEADER, timestamp);
            headers.set(NoticeSigner.SIGNATURE_HEADER, NoticeSigner.sign(secret, timestamp, body));
            rest.exchange(base + "/pix/settlements", HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
            log.info("PIX " + entry.getEndToEndId() + " accepted by the receiver");
            return NoticeResult.accepted();
        } catch (HttpStatusCodeException e) {
            if (e.getStatusCode().is4xxClientError()) {
                ReturnReason reason = reasonOf(e.getResponseBodyAsString());
                log.info("PIX " + entry.getEndToEndId() + " refused by the receiver: " + reason);
                return NoticeResult.refused(reason);
            }
            log.warn("PIX " + entry.getEndToEndId() + ": receiver answered " + e.getStatusCode());
            return NoticeResult.unavailable();
        } catch (RestClientException | java.io.IOException e) {
            log.warn("PIX " + entry.getEndToEndId() + ": receiver unavailable (" + e.getMessage() + ")");
            return NoticeResult.unavailable();
        }
    }

    /*error codes of the receiver (CINEGATE-PARTNER-SIMULATOR) -> reason shown in the bank app*/
    static ReturnReason reasonOf(String body) {
        int code;
        try {
            code = JSON.readTree(body == null ? "{}" : body).path("errorCode").asInt(0);
        } catch (java.io.IOException e) {
            code = 0;
        }
        switch (code) {
            case 9016:
                return ReturnReason.CHARGE_EXPIRED;
            case 9017:
                return ReturnReason.CHARGE_NOT_PENDING;
            case 9021:
                return ReturnReason.UNKNOWN_CODE;
            case 9024:
                return ReturnReason.AMOUNT_MISMATCH;
            default:
                return ReturnReason.REJECTED;
        }
    }

    /*the amount of the charge with 2 decimals ("25.0" -> 25.00); an invalid one is not a charge the bank pays*/
    private static BigDecimal amountOf(JsonNode charge) {
        try {
            return Amounts.of(new BigDecimal(charge.path("amount").asText("")));
        } catch (IllegalArgumentException e) {
            throw new ApiException(ApiError.UNKNOWN_PIX_CODE);
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }

    private static LocalDateTime time(JsonNode node, String field) {
        String value = text(node, field);
        return value == null ? null : LocalDateTime.parse(value.length() > 19 ? value.substring(0, 19) : value);
    }
}
