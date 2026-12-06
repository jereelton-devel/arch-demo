package com.huntercodexs.cinegate.users.identity.service;

import com.huntercodexs.cinegate.users.config.error.ApiError;
import com.huntercodexs.cinegate.users.config.error.ApiException;
import com.huntercodexs.cinegate.users.database.model.PersonalDataAccessLogEntity;
import com.huntercodexs.cinegate.users.database.model.UserEntity;
import com.huntercodexs.cinegate.users.database.repository.PersonalDataAccessLogRepository;
import com.huntercodexs.cinegate.users.database.repository.UserRepository;
import com.huntercodexs.cinegate.users.domain.PublicId;
import com.huntercodexs.cinegate.users.identity.dto.InvoiceIdentityDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Identity of the customer for the invoice of an order (spec 016, R3/R7): the only answer of this service with the
 * complete CPF. Every answer is recorded (without the CPF).
 */
@Slf4j
@Service
public class InvoiceIdentityService {

    private final UserRepository users;
    private final PersonalDataAccessLogRepository accessLog;
    private final Clock clock;

    public InvoiceIdentityService(UserRepository users, PersonalDataAccessLogRepository accessLog, Clock clock) {
        this.users = users;
        this.accessLog = accessLog;
        this.clock = clock;
    }

    @Transactional
    public InvoiceIdentityDto identity(String userId, String orderId, String accessCode) {
        if (!PublicId.isValid(orderId)) {
            throw new IllegalArgumentException("invalid orderId: " + orderId);
        }
        UserEntity user = users.findByPublicId(userId).orElseThrow(() -> new ApiException(ApiError.USER_NOT_FOUND));
        if (user.getDocument() == null) {
            throw new ApiException(ApiError.CUSTOMER_DOCUMENT_MISSING);
        }
        accessLog.save(PersonalDataAccessLogEntity.invoiceBuyer(user.getId(), orderId, accessCode,
                LocalDateTime.now(clock).withNano(0)));
        log.info("Invoice identity of user " + user.getPublicId() + " revealed for order " + orderId);
        return new InvoiceIdentityDto(user.getName(), user.getDocument().value());
    }
}
