package com.huntercodexs.archdemo.useraddresses.database.repository;

import com.huntercodexs.archdemo.useraddresses.database.model.UserAddressEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserAddressRepository extends JpaRepository<UserAddressEntity, Long> {

    List<UserAddressEntity> findByUserIdOrderByIdAsc(Long userId);

    List<UserAddressEntity> findAllByOrderByIdAsc();
}
