package com.huntercodexs.banksimulator.service;

import com.huntercodexs.banksimulator.config.error.ApiError;
import com.huntercodexs.banksimulator.config.error.ApiException;
import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.CardEntity;
import com.huntercodexs.banksimulator.database.repository.CardRepository;
import com.huntercodexs.banksimulator.domain.CardNumbers;
import com.huntercodexs.banksimulator.domain.CardStatus;
import com.huntercodexs.banksimulator.dto.CardDto;
import com.huntercodexs.banksimulator.dto.IssuedCardDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Virtual debit card of the account of the session (spec 043): issued with the password and shown only once; a new
 * card cancels the old one; blocked and unblocked with the password.
 */
@Slf4j
@Service
public class CardService {

    @Autowired
    CardRepository cards;

    @Autowired
    SessionService sessions;

    @Autowired
    Clock clock;

    @Value("${bank.card.bin:506799}")
    String bin = "506799";

    @Value("${bank.card.number-secret:bank-demo-card-secret-0001}")
    String secret = "bank-demo-card-secret-0001";

    @Value("${bank.card.validity-years:5}")
    int validityYears = 5;

    public CardDto mine(AccountEntity account) {
        return toDto(current(account).orElseThrow(() -> new ApiException(ApiError.NO_CARD)), account);
    }

    public IssuedCardDto issue(AccountEntity account, String password) {
        sessions.checkPassword(account, password, ApiError.WRONG_PASSWORD);
        current(account).ifPresent(old -> {
            old.cancel();
            cards.save(old);
        });
        String number = CardNumbers.newNumber(bin);
        String cvv = CardNumbers.newCvv();
        String expiry = CardNumbers.expiryFrom(LocalDate.now(clock), validityYears);
        CardEntity card = cards.save(CardEntity.issue(account, numberHash(number), number.substring(12), expiry,
                cvvHash(number, cvv), LocalDateTime.now(clock).withNano(0)));
        log.info("Debit card *" + card.getLast4() + " issued to account " + account.getBranch() + "/" + account.getNumber());
        return new IssuedCardDto(number, expiry, cvv, account.getHolderName(), card.getLast4(), card.getStatus().name());
    }

    public CardDto block(AccountEntity account, String password, boolean blocked) {
        sessions.checkPassword(account, password, ApiError.WRONG_PASSWORD);
        CardEntity card = current(account).orElseThrow(() -> new ApiException(ApiError.NO_CARD));
        if (blocked) {
            card.block();
        } else {
            card.unblock();
        }
        return toDto(cards.save(card), account);
    }

    String numberHash(String number) {
        return CardNumbers.hmac(secret, "number:" + CardNumbers.digits(number));
    }

    String cvvHash(String number, String cvv) {
        return CardNumbers.hmac(secret, "cvv:" + CardNumbers.digits(number) + ":" + (cvv == null ? "" : cvv.trim()));
    }

    private Optional<CardEntity> current(AccountEntity account) {
        return cards.findFirstByAccountAndStatusNot(account, CardStatus.CANCELED);
    }

    private static CardDto toDto(CardEntity card, AccountEntity account) {
        return new CardDto(card.getLast4(), card.getExpiry(), card.getStatus().name(), account.getHolderName());
    }
}
