package com.huntercodexs.cinegate.shortener.database.repository;

import com.huntercodexs.cinegate.shortener.database.model.ShortLinkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

public interface ShortLinkRepository extends JpaRepository<ShortLinkEntity, Long> {

    Optional<ShortLinkEntity> findByCode(String code);

    boolean existsByCode(String code);

    /*one UPDATE per click: concurrent clicks never conflict nor get lost*/
    @Transactional
    @Modifying
    @Query("UPDATE ShortLinkEntity l SET l.clickCount = l.clickCount + 1, l.lastClickedAt = :now WHERE l.id = :id")
    int registerClick(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Transactional
    @Modifying
    @Query("DELETE FROM ShortLinkEntity l WHERE l.expiresAt < :limit")
    int deleteExpiredBefore(@Param("limit") LocalDateTime limit);
}
