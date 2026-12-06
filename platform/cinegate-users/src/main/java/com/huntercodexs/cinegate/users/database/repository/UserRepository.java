package com.huntercodexs.cinegate.users.database.repository;

import com.huntercodexs.cinegate.users.database.model.UserEntity;
import com.huntercodexs.cinegate.users.domain.Cpf;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByPublicId(String publicId);

    Optional<UserEntity> findByEmail(String email);

    boolean existsByDocument(Cpf document);

    List<UserEntity> findAllByOrderByIdAsc();
}
