package com.huntercodexs.cinegate.partnersimulator.service;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ChargeRepository;
import com.huntercodexs.cinegate.partnersimulator.domain.CardPayment;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeMethod;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeStatus;
import com.huntercodexs.cinegate.partnersimulator.dto.checkout.CardPaymentRequestDto;
import com.huntercodexs.cinegate.partnersimulator.dto.checkout.CheckoutChargeDto;
import com.huntercodexs.cinegate.partnersimulator.dto.checkout.PixPaymentRequestDto;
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
 * Public checkout of the partner (spec 034): the card checkout page and the PIX of the simulated bank app. The charge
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

    @Value("${partner.name:Cine Demo}")
    String partnerName = "Cine Demo";

    /*spec 036: the name shown is the one of the cinema of the charge (null in tests = partnerName)*/
    @Autowired(required = false)
    Tenants tenants;

    @Transactional(readOnly = true)
    public CheckoutChargeDto view(String chargeId) {
        return toDto(byChargeId(chargeId));
    }

    /** Resolves the PIX "copia e cola" typed in the simulated bank app. */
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

    public CheckoutChargeDto payWithPix(String chargeId, PixPaymentRequestDto request) {
        ChargeEntity charge = byChargeId(chargeId);
        ChargeEntity coded = byPixCode(request.getPixCode());
        if (!coded.getChargeId().equals(charge.getChargeId())) {
            throw new ApiException(ApiError.PIX_CODE_MISMATCH);
        }
        payable(charge, ChargeMethod.PIX);
        boolean approved = "APPROVED".equals(request.getOutcome());
        log.info("Checkout: PIX payment of charge " + chargeId + " -> " + request.getOutcome());
        charges.pay(charge.getChargeId(), approved, approved, false);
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
