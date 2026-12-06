package com.huntercodexs.cinegate.useraddresses.service;

import com.huntercodexs.cinegate.useraddresses.domain.PublicId;
import com.huntercodexs.cinegate.useraddresses.client.CepClient;
import com.huntercodexs.cinegate.useraddresses.client.UsersClient;
import com.huntercodexs.cinegate.useraddresses.config.error.ApiError;
import com.huntercodexs.cinegate.useraddresses.config.error.ApiException;
import com.huntercodexs.cinegate.useraddresses.database.model.UserAddressEntity;
import com.huntercodexs.cinegate.useraddresses.database.repository.UserAddressRepository;
import com.huntercodexs.cinegate.useraddresses.dto.CepResponseDto;
import com.huntercodexs.cinegate.useraddresses.dto.UserAddressRequestDto;
import com.huntercodexs.cinegate.useraddresses.dto.UserAddressResponseDto;
import com.huntercodexs.cinegate.useraddresses.mapper.UserAddressMapper;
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

    public List<UserAddressResponseDto> list(String userId) {
        if (userId != null && !PublicId.isValid(userId)) {
            throw new ApiException(ApiError.INVALID_DATA);
        }
        List<UserAddressEntity> entities = userId == null
                ? repository.findAllByOrderByIdAsc()
                : repository.findByUserIdOrderByIdAsc(userId);
        return entities.stream().map(UserAddressMapper::toResponse).collect(Collectors.toList());
    }

    public UserAddressResponseDto get(String id) {
        return UserAddressMapper.toResponse(find(id));
    }

    public void delete(String id) {
        repository.delete(find(id));
    }

    private UserAddressEntity find(String id) {
        return repository.findByPublicId(id).orElseThrow(() -> new ApiException(ApiError.ADDRESS_NOT_FOUND));
    }
}
