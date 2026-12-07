package com.huntercodexs.cinegate.partnerintegration.database.model;

import com.huntercodexs.cinegate.partnerintegration.database.converter.BaseUrlConverter;
import com.huntercodexs.cinegate.partnerintegration.domain.BaseUrl;
import com.huntercodexs.cinegate.partnerintegration.domain.CinemaAddress;
import com.huntercodexs.cinegate.partnerintegration.domain.ConnectorType;
import com.huntercodexs.cinegate.partnerintegration.domain.PublicId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;

/**
 * A partner (cinema operator) integrated with the platform. The API key is not stored here: it comes from the
 * configuration (partner.api-keys[CODE]), like any other sensitive setting.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "partners")
@Table(name = "partners", uniqueConstraints = {
        @UniqueConstraint(name = "uk_partners_public_id", columnNames = "publicId"),
        @UniqueConstraint(name = "uk_partners_code", columnNames = "code")})
public class PartnerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /*Spec 025: the only id that leaves this database*/
    @Column(nullable = false, length = 36, updatable = false)
    private String publicId = PublicId.newId();

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Convert(converter = BaseUrlConverter.class)
    @Column(nullable = false, length = 200)
    private BaseUrl baseUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConnectorType connectorType;

    /*address of the cinema (spec 036); null on partners registered before it*/
    @Column(length = 9)
    private String postalCode;

    @Column(length = 120)
    private String street;

    @Column(length = 20)
    private String number;

    @Column(length = 120)
    private String district;

    @Column(length = 120)
    private String city;

    @Column(length = 2)
    private String state;

    /** The cinema address, or null when the partner has none. */
    public CinemaAddress getAddress() {
        return city == null ? null : new CinemaAddress(postalCode, street, number, district, city, state);
    }

    /** Spec 036: where the cinema of the partner is. */
    public PartnerEntity locatedAt(CinemaAddress address) {
        this.postalCode = address.getPostalCode();
        this.street = address.getStreet();
        this.number = address.getNumber();
        this.district = address.getDistrict();
        this.city = address.getCity();
        this.state = address.getState();
        return this;
    }

    public static PartnerEntity register(String code, String name, BaseUrl baseUrl, ConnectorType connectorType) {
        PartnerEntity partner = new PartnerEntity();
        partner.code = code;
        partner.name = name;
        partner.baseUrl = baseUrl;
        partner.connectorType = connectorType;
        return partner;
    }
}
