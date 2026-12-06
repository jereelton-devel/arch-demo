package com.huntercodexs.cinegate.users.database.model;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * Record of each response with personal data in full (LGPD art. 37; spec 016, R7): who asked (Access-Code), whose
 * data, for what purpose and in which operation (e.g. the order of the invoice). Never stores the personal data.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "personal_data_access_log")
@Table(name = "personal_data_access_log", indexes = {
        @Index(name = "idx_personal_data_access_subject", columnList = "subjectType,subjectId")})
public class PersonalDataAccessLogEntity {

    public static final String SUBJECT_USER = "USER";
    public static final String PURPOSE_INVOICE_BUYER = "INVOICE_BUYER";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 40)
    private String accessCode;

    @Column(nullable = false, length = 20)
    private String subjectType;

    @Column(nullable = false)
    private Long subjectId;

    @Column(nullable = false, length = 40)
    private String purpose;

    @Column(length = 60)
    private String reference;

    @Column(nullable = false)
    private LocalDateTime accessedAt;

    /*CPF of the customer revealed to CINEGATE-ORDER for the invoice of an order ("CPF na nota")*/
    public static PersonalDataAccessLogEntity invoiceBuyer(Long userId, String orderId, String accessCode,
                                                           LocalDateTime now) {
        PersonalDataAccessLogEntity entry = new PersonalDataAccessLogEntity();
        entry.accessCode = accessCode == null || accessCode.trim().isEmpty() ? null
                : accessCode.trim().substring(0, Math.min(accessCode.trim().length(), 40));
        entry.subjectType = SUBJECT_USER;
        entry.subjectId = userId;
        entry.purpose = PURPOSE_INVOICE_BUYER;
        entry.reference = "order:" + orderId;
        entry.accessedAt = now;
        return entry;
    }
}
