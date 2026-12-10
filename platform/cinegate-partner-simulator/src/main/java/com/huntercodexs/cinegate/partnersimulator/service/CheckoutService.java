package com.huntercodexs.cinegate.partnersimulator.service;

import com.huntercodexs.cinegate.partnersimulator.card.DebitResult;
import com.huntercodexs.cinegate.partnersimulator.card.CardIssuerClient;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ChargeRepository;
import com.huntercodexs.cinegate.partnersimulator.domain.CardPayment;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeMethod;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeStatus;
import com.huntercodexs.cinegate.partnersimulator.dto.checkout.CardPaymentRequestDto;
import com.huntercodexs.cinegate.partnersimulator.dto.checkout.CheckoutChargeDto;
import com.huntercodexs.cinegate.partnersimulator.dto.checkout.PixSettlementRequestDto;
import com.huntercodexs.cinegate.partnersimulator.mapper.SimulatorMapper;
import lombok.extern.slf4j.Slf4j;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.Tenants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Public checkout of the partner (spec 034): the card checkout page, the PIX looked up by the bank of the payer and its
 * settlement notice (spec 042). The charge
 * id (random UUID) is the payment link, as in a real checkout. The payment itself is the same as the demo control
 * (ChargeService.pay): it sells the seats and announces CHARGE_PAID / INVOICE_ISSUED or CHARGE_REFUSED. The card data
 * only decides the outcome (test cards) and is discarded.
 */
@Slf4j
@Service
@Transactional
public class CheckoutService {

    @Autowired
    ChargeRepository chargeRepository;

    @Autowired
    ChargeService charges;

    @Autowired
    Clock clock;

    @Autowired
    CardIssuerClient cardIssuers;

    @Value("${partner.name:Cine Demo}")
    String partnerName = "Cine Demo";

    /*spec 036: the name shown is the one of the cinema of the charge (null in tests = partnerName)*/
    @Autowired(required = false)
    Tenants tenants;

    @Transactional(readOnly = true)
    public CheckoutChargeDto view(String chargeId) {
        return toDto(byChargeId(chargeId));
    }

    /** Resolves the PIX "copia e cola" for the bank of the payer, before the payment (spec 042). */
    @Transactional(readOnly = true)
    public CheckoutChargeDto viewPix(String pixCode) {
        return toDto(byPixCode(pixCode));
    }

    public CheckoutChargeDto payWithCard(String chargeId, CardPaymentRequestDto request) {
        ChargeEntity charge = payable(byChargeId(chargeId), ChargeMethod.CREDIT_CARD);
        CardPayment card = CardPayment.of(request.getHolder(), request.getNumber(), request.getExpiry(),
                request.getCvv(), LocalDate.now(clock));
        log.info("Checkout: card payment of charge " + chargeId + " -> " + card.outcome());
        charges.pay(charge.getChargeId(), card.outcome().approved(), card.outcome().issueInvoice(), false);
        return toDto(charge);
    }

    /**
     * Debit card (spec 043): the card is checked here (fields only), then the bank of the card, found by its BIN,
     * authorizes and debits. Approved -> the charge is paid with the authorization code. Declined -> 9027 with the
     * reason and the charge stays pending (the customer may try another card). The card data is not stored nor logged.
     */
    public CheckoutChargeDto payWithDebit(String chargeId, CardPaymentRequestDto request) {
        ChargeEntity charge = payable(byChargeId(chargeId), ChargeMethod.DEBIT_CARD);
        CardPayment.of(request.getHolder(), request.getNumber(), request.getExpiry(), request.getCvv(),
                LocalDate.now(clock));
        String digits = request.getNumber().replaceAll("[\\s-]", "");
        String bin = cardIssuers.issuerOf(digits).orElse(null);
        if (bin == null) {
            log.info("Checkout: debit of charge " + chargeId + " declined (card not accepted)");
            throw declined("CARD_NOT_ACCEPTED");
        }
        String tenant = charge.getReservation().getShowtime().getTenant();
        DebitResult result = cardIssuers.authorize(bin, tenant, charge.getChargeId(), request.getHolder().trim(),
                digits, request.getExpiry().trim(), request.getCvv().trim(), charge.getAmount().amount(),
                charge.getReservation().getShowtime().getMovieTitle());
        if (!result.isApproved()) {
            log.info("Checkout: debit of charge " + chargeId + " declined by the bank (" + result.getDeclineReason() + ")");
            throw declined(result.getDeclineReason());
        }
        try {
            charges.settleDebit(charge.getChargeId(), bin, result.getAuthorizationCode());
        } catch (RuntimeException e) {
            /*debited but the charge could not be paid (expired meanwhile): the money goes back at once*/
            log.warn("Checkout: debit " + result.getAuthorizationCode() + " of charge " + chargeId
                    + " given back: " + e.getMessage());
            cardIssuers.refund(bin, tenant, result.getAuthorizationCode());
            throw e;
        }
        return toDto(charge);
    }

    private static ApiException declined(String reason) {
        return new ApiException(ApiError.DEBIT_DECLINED, ApiError.DEBIT_DECLINED.getMessage() + " [" + reason + "]",
                reason);
    }

    /**
     * Notice of the bank of the payer (spec 042): the PIX of the charge was paid. The signature is checked by the
     * controller. Same end-to-end id again = same answer (the bank repeats the notice when it gets no answer).
     */
    public CheckoutChargeDto settlePix(PixSettlementRequestDto request) {
        ChargeEntity charge = byPixCode(request.getPixCode());
        if (request.getEndToEndId().equals(charge.getTransactionId())) {
            return toDto(charge);
        }
        if (charge.getAmount().amount().compareTo(request.getAmount()) != 0) {
            throw new ApiException(ApiError.PIX_AMOUNT_MISMATCH);
        }
        payable(charge, ChargeMethod.PIX);
        log.info("PIX of charge " + charge.getChargeId() + " settled by " + request.getPayerBank() + " ("
                + request.getEndToEndId() + ")");
        charges.settlePix(charge.getChargeId(), request.getEndToEndId());
        return toDto(charge);
    }

    /*right method, still pending and within the deadline; otherwise the page shows the status instead of paying*/
    private ChargeEntity payable(ChargeEntity charge, ChargeMethod method) {
        if (charge.getMethod() != method) {
            throw new ApiException(ApiError.PAYMENT_METHOD_MISMATCH,
                    ApiError.PAYMENT_METHOD_MISMATCH.getMessage() + " [" + charge.getMethod() + "]");
        }
        if (charge.getStatus() == ChargeStatus.EXPIRED || charge.isDue(LocalDateTime.now(clock))) {
            throw new ApiException(ApiError.CHARGE_EXPIRED);
        }
        if (!charge.isPending()) {
            throw new ApiException(ApiError.CHARGE_NOT_PENDING,
                    ApiError.CHARGE_NOT_PENDING.getMessage() + " [" + charge.getStatus() + "]");
        }
        return charge;
    }

    private ChargeEntity byPixCode(String pixCode) {
        String chargeId = SimulatorMapper.chargeIdOfPix(pixCode);
        if (chargeId == null) {
            throw new ApiException(ApiError.PIX_CODE_MISMATCH);
        }
        ChargeEntity charge = chargeRepository.findByChargeId(chargeId)
                .orElseThrow(() -> new ApiException(ApiError.PIX_CODE_MISMATCH));
        if (charge.getMethod() != ChargeMethod.PIX || !SimulatorMapper.pixPayload(charge).equals(pixCode.trim())) {
            throw new ApiException(ApiError.PIX_CODE_MISMATCH);
        }
        return charge;
    }

    private ChargeEntity byChargeId(String chargeId) {
        return chargeRepository.findByChargeId(chargeId)
                .orElseThrow(() -> new ApiException(ApiError.CHARGE_NOT_FOUND));
    }

    private CheckoutChargeDto toDto(ChargeEntity charge) {
        String name = tenants == null ? partnerName
                : tenants.byCodeOrMain(charge.getReservation().getShowtime().getTenant()).getName();
        return SimulatorMapper.toCheckout(charge, name);
    }
}
