package com.huntercodexs.archdemo.users.database.repository;

import com.huntercodexs.archdemo.users.database.model.UserEntity;
import com.huntercodexs.archdemo.users.domain.Cpf;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByEmail(String email);

    boolean existsByDocument(Cpf document);

    List<UserEntity> findAllByOrderByIdAsc();
}
