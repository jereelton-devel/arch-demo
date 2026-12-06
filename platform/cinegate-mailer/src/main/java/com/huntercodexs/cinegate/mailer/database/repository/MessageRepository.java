package com.huntercodexs.cinegate.mailer.database.repository;

import com.huntercodexs.cinegate.mailer.database.model.MessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MessageRepository extends JpaRepository<MessageEntity, Long> {

    List<MessageEntity> findByUserIdOrderByIdAsc(String userId);

    Optional<MessageEntity> findByPublicId(String publicId);

    List<MessageEntity> findAllByOrderByIdAsc();
}
