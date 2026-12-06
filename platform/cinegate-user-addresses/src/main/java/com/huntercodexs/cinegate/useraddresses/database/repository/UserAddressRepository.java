package com.huntercodexs.cinegate.useraddresses.database.repository;

import com.huntercodexs.cinegate.useraddresses.database.model.UserAddressEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserAddressRepository extends JpaRepository<UserAddressEntity, Long> {

    List<UserAddressEntity> findByUserIdOrderByIdAsc(String userId);

    Optional<UserAddressEntity> findByPublicId(String publicId);

    List<UserAddressEntity> findAllByOrderByIdAsc();
}
