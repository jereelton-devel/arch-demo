package com.huntercodexs.cinegate.partnerintegration.database.model;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDateTime;

/**
 * Row of the lock of a scheduled job (spec 018, R5). Mapped only so that Hibernate ({@code ddl-auto=update}) creates
 * the table in existing databases; the lock itself is read and written by {@code job.JobLock} with the database
 * clock.
 */
@Getter
@Entity
@Table(name = "scheduled_locks")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ScheduledLockEntity {

    @Id
    @Column(length = 64)
    private String name;

    @Column(nullable = false, columnDefinition = "datetime(3)")
    private LocalDateTime lockedUntil;

    @Column(nullable = false, columnDefinition = "datetime(3)")
    private LocalDateTime lockedAt;

    @Column(nullable = false)
    private String lockedBy;
}
