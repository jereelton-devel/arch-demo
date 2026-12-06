package com.huntercodexs.cinegate.mailer.database.model;

import com.huntercodexs.cinegate.mailer.domain.PublicId;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity(name = "messages")
@Table(name = "messages", indexes = @Index(name = "idx_messages_user", columnList = "userId"),
        uniqueConstraints = @UniqueConstraint(name = "uk_messages_public_id", columnNames = "publicId"))
public class MessageEntity {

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

    @Column(nullable = false, length = 160)
    private String recipient;

    @Column(nullable = false, length = 200)
    private String subject;

    @Lob
    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MessageStatus status;

    @Column(length = 500)
    private String errorMessage;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column
    private LocalDateTime sentAt;
}
