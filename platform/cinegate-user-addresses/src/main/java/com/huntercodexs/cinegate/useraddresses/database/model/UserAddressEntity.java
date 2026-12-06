package com.huntercodexs.cinegate.useraddresses.database.model;

import com.huntercodexs.cinegate.useraddresses.domain.PublicId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity(name = "user_addresses")
@Table(name = "user_addresses", indexes = @Index(name = "idx_user_addresses_user", columnList = "userId"),
        uniqueConstraints = @UniqueConstraint(name = "uk_user_addresses_public_id", columnNames = "publicId"))
public class UserAddressEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /*Spec 025: the only id that leaves this database*/
    @Setter(AccessLevel.NONE)
    @Column(nullable = false, length = 36, updatable = false)
    private String publicId = PublicId.newId();

    /*public id in CINEGATE-USERS (no foreign key: each service owns its database)*/
    @Column(nullable = false, length = 36)
    private String userId;

    @Column(nullable = false, length = 8)
    private String postalCode;

    @Column(length = 160)
    private String street;

    @Column(nullable = false, length = 20)
    private String number;

    @Column(length = 120)
    private String complement;

    @Column(length = 120)
    private String neighborhood;

    @Column(length = 120)
    private String city;

    @Column(length = 2)
    private String state;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
