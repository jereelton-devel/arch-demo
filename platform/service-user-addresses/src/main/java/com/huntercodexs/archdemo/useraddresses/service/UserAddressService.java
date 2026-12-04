package com.huntercodexs.archdemo.useraddresses.service;

import com.huntercodexs.archdemo.useraddresses.client.CepClient;
import com.huntercodexs.archdemo.useraddresses.client.UsersClient;
import com.huntercodexs.archdemo.useraddresses.config.error.ApiError;
import com.huntercodexs.archdemo.useraddresses.config.error.ApiException;
import com.huntercodexs.archdemo.useraddresses.database.model.UserAddressEntity;
import com.huntercodexs.archdemo.useraddresses.database.repository.UserAddressRepository;
import com.huntercodexs.archdemo.useraddresses.dto.CepResponseDto;
import com.huntercodexs.archdemo.useraddresses.dto.UserAddressRequestDto;
import com.huntercodexs.archdemo.useraddresses.dto.UserAddressResponseDto;
import com.huntercodexs.archdemo.useraddresses.mapper.UserAddressMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class UserAddressService {

    @Autowired
    UserAddressRepository repository;

    @Autowired
    UsersClient usersClient;

    @Autowired
    CepClient cepClient;

    /*no @Transactional here: remote calls must not hold a database transaction open*/
    public UserAddressResponseDto create(UserAddressRequestDto request) {
        usersClient.ensureUserExists(request.getUserId());
        CepResponseDto cep = cepClient.lookup(UserAddressMapper.normalizePostalCode(request.getPostalCode()));
        UserAddressEntity entity = UserAddressMapper.toEntity(request, cep);
        entity.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC).withNano(0));
        return UserAddressMapper.toResponse(repository.save(entity));
    }

    public List<UserAddressResponseDto> list(Long userId) {
        List<UserAddressEntity> entities = userId == null
                ? repository.findAllByOrderByIdAsc()
                : repository.findByUserIdOrderByIdAsc(userId);
        return entities.stream().map(UserAddressMapper::toResponse).collect(Collectors.toList());
    }

    public UserAddressResponseDto get(Long id) {
        return UserAddressMapper.toResponse(find(id));
    }

    public void delete(Long id) {
        repository.delete(find(id));
    }

    private UserAddressEntity find(Long id) {
        return repository.findById(id).orElseThrow(() -> new ApiException(ApiError.ADDRESS_NOT_FOUND));
    }
}
