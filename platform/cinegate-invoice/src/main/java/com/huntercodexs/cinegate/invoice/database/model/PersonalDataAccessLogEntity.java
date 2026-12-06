package com.huntercodexs.cinegate.invoice.database.model;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * Record of each response with personal data in full (LGPD art. 37; spec 016, R7): who asked (Access-Code and
 * partner), which record, for what purpose and when. Never stores the personal data itself.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "personal_data_access_log")
@Table(name = "personal_data_access_log", indexes = {
        @Index(name = "idx_personal_data_access_subject", columnList = "subjectType,subjectId")})
public class PersonalDataAccessLogEntity {

    public static final String SUBJECT_INVOICE = "INVOICE";
    public static final String PURPOSE_PARTNER_INVOICE = "PARTNER_OWN_INVOICE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 40)
    private String accessCode;

    /*public id of the partner (spec 025); subjectId is the internal id of the record in this database*/
    @Column(length = 36)
    private String requesterPartnerId;

    @Column(nullable = false, length = 20)
    private String subjectType;

    @Column(nullable = false)
    private Long subjectId;

    @Column(nullable = false, length = 40)
    private String purpose;

    @Column(nullable = false)
    private LocalDateTime accessedAt;

    public static PersonalDataAccessLogEntity invoiceToPartner(Long invoiceId, String partnerId, String accessCode,
                                                               LocalDateTime now) {
        PersonalDataAccessLogEntity entry = new PersonalDataAccessLogEntity();
        entry.accessCode = accessCode == null || accessCode.trim().isEmpty() ? null : truncate(accessCode.trim(), 40);
        entry.requesterPartnerId = partnerId;
        entry.subjectType = SUBJECT_INVOICE;
        entry.subjectId = invoiceId;
        entry.purpose = PURPOSE_PARTNER_INVOICE;
        entry.accessedAt = now;
        return entry;
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
