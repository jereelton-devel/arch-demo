package com.huntercodexs.banksimulator.service;

import com.huntercodexs.banksimulator.card.Merchant;
import com.huntercodexs.banksimulator.config.error.ApiError;
import com.huntercodexs.banksimulator.config.error.ApiException;
import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.CardAuthorizationEntity;
import com.huntercodexs.banksimulator.database.model.CardEntity;
import com.huntercodexs.banksimulator.database.repository.AccountRepository;
import com.huntercodexs.banksimulator.database.repository.CardAuthorizationRepository;
import com.huntercodexs.banksimulator.database.repository.CardRepository;
import com.huntercodexs.banksimulator.domain.Amounts;
import com.huntercodexs.banksimulator.domain.AuthorizationStatus;
import com.huntercodexs.banksimulator.domain.CardNumbers;
import com.huntercodexs.banksimulator.domain.CardStatus;
import com.huntercodexs.banksimulator.dto.AuthorizationDto;
import com.huntercodexs.banksimulator.dto.AuthorizationRequestDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * The bank as the issuer of the debit card (spec 043): the merchant (cinema) asks the authorization of a purchase; the
 * bank checks the card and the balance and debits at once. One authorization per merchant reference (a repeated
 * request gets the same answer, nothing debited again). Declines never debit and never say more than the reason.
 */
@Slf4j
@Service
public class CardAuthorizationService {

    @Autowired
    CardRepository cards;

    @Autowired
    CardAuthorizationRepository authorizations;

    @Autowired
    AccountRepository accounts;

    @Autowired
    CardService cardService;

    @Autowired
    Ledger ledger;

    @Autowired
    Clock clock;

    public AuthorizationDto authorize(Merchant merchant, AuthorizationRequestDto request) {
        String reference = request.getMerchantReference().trim();
        Optional<CardAuthorizationEntity> repeated = authorizations.findByMerchantIdAndMerchantReference(
                merchant.getId(), reference);
        if (repeated.isPresent()) {
            return toDto(repeated.get());
        }
        BigDecimal amount;
        try {
            amount = Amounts.of(request.getAmount());
        } catch (IllegalArgumentException e) {
            throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [amount]");
        }
        String number = CardNumbers.digits(request.getNumber());
        CardEntity card = cards.findByNumberHash(cardService.numberHash(number))
                .filter(found -> found.getStatus() != CardStatus.CANCELED)
                .orElseThrow(() -> decline(merchant, ApiError.INVALID_CARD));
        if (!card.getExpiry().equals(request.getExpiry().trim())) {
            throw decline(merchant, ApiError.INVALID_CARD);
        }
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);
        if (CardNumbers.isExpired(card.getExpiry(), LocalDate.now(clock))) {
            throw decline(merchant, ApiError.CARD_EXPIRED);
        }
        if (card.getStatus() == CardStatus.BLOCKED) {
            throw decline(merchant, ApiError.CARD_BLOCKED);
        }
        if (!card.getCvvHash().equals(cardService.cvvHash(number, request.getCvv()))) {
            throw decline(merchant, ApiError.WRONG_CVV);
        }
        /*the account of the card is a lazy proxy outside a transaction: read it by its id*/
        AccountEntity account = accounts.findById(card.getAccount().getId()).orElseThrow(IllegalStateException::new);
        if (account.isLocked(now)) {
            throw decline(merchant, ApiError.ACCOUNT_LOCKED);
        }
        CardAuthorizationEntity authorization;
        try {
            authorization = ledger.cardDebit(card.getId(), merchant, reference, request.getDescription(), amount,
                    CardNumbers.newAuthorizationCode(), now);
        } catch (ApiException e) {
            /*insufficient balance*/
            log.info("Debit card purchase at " + merchant.getName() + " declined: " + e.getErrorCode());
            throw e;
        } catch (DataIntegrityViolationException e) {
            /*the same reference at the same time: the other request won*/
            return authorizations.findByMerchantIdAndMerchantReference(merchant.getId(), reference)
                    .map(CardAuthorizationService::toDto).orElseThrow(() -> e);
        }
        log.info("Debit card *" + card.getLast4() + ": " + amount + " authorized to " + merchant.getName() + " ("
                + authorization.getAuthorizationCode() + ")");
        return toDto(authorization);
    }

    public AuthorizationDto refund(Merchant merchant, String authorizationCode) {
        CardAuthorizationEntity authorization = authorizations
                .findByAuthorizationCodeAndMerchantId(authorizationCode, merchant.getId())
                .orElseThrow(() -> new ApiException(ApiError.AUTHORIZATION_NOT_FOUND));
        if (authorization.getStatus() == AuthorizationStatus.REFUNDED) {
            return toDto(authorization);
        }
        CardAuthorizationEntity refunded = ledger.cardRefund(authorization.getId(), LocalDateTime.now(clock).withNano(0));
        log.info("Debit card authorization " + authorizationCode + " refunded by " + merchant.getName());
        return toDto(refunded);
    }

    private static ApiException decline(Merchant merchant, ApiError reason) {
        log.info("Debit card purchase at " + merchant.getName() + " declined: " + reason.getErrorCode());
        return new ApiException(reason);
    }

    private static AuthorizationDto toDto(CardAuthorizationEntity authorization) {
        return new AuthorizationDto(authorization.getAuthorizationCode(), authorization.getStatus().name(),
                authorization.getAmount(), authorization.getMerchantReference(), authorization.getCreatedAt(),
                authorization.getRefundedAt());
    }
}
