package com.huntercodexs.cinegate.users.service;

import com.huntercodexs.cinegate.users.account.client.CredentialClient;
import com.huntercodexs.cinegate.users.config.error.ApiError;
import com.huntercodexs.cinegate.users.config.error.ApiException;
import com.huntercodexs.cinegate.users.database.model.UserEntity;
import com.huntercodexs.cinegate.users.database.repository.AccountTokenRepository;
import com.huntercodexs.cinegate.users.database.repository.UserRepository;
import com.huntercodexs.cinegate.users.dto.UserRequestDto;
import com.huntercodexs.cinegate.users.dto.UserResponseDto;
import com.huntercodexs.cinegate.users.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
public class UserService {

    @Autowired
    UserRepository userRepository;

    @Autowired
    CredentialClient credentialClient;

    @Autowired
    AccountTokenRepository accountTokenRepository;

    @Transactional
    public UserResponseDto create(UserRequestDto request) {
        ensureEmailIsFree(request.getEmail(), null);
        UserEntity entity = new UserEntity();
        UserMapper.copyToEntity(request, entity);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return UserMapper.toResponse(save(entity));
    }

    @Transactional(readOnly = true)
    public List<UserResponseDto> list(String email) {
        if (email != null && !email.trim().isEmpty()) {
            return userRepository.findByEmail(UserMapper.normalizeEmail(email))
                    .map(user -> java.util.Collections.singletonList(UserMapper.toResponse(user)))
                    .orElse(java.util.Collections.emptyList());
        }
        return userRepository.findAllByOrderByIdAsc().stream().map(UserMapper::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public UserResponseDto get(String id) {
        return UserMapper.toResponse(find(id));
    }

    @Transactional
    public UserResponseDto update(String id, UserRequestDto request) {
        UserEntity entity = find(id);
        ensureCustomerEmailIsKept(entity, request.getEmail());
        ensureEmailIsFree(request.getEmail(), entity.getId());
        UserMapper.copyToEntity(request, entity);
        entity.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC).withNano(0));
        return UserMapper.toResponse(save(entity));
    }

    @Transactional
    public void delete(String id) {
        UserEntity user = find(id);
        /*spec 017: account tokens reference the user (FK)*/
        accountTokenRepository.deleteByUserId(user.getId());
        userRepository.delete(user);
        /*spec 015: a self signed-up customer (has a CPF) also loses the login credential (best effort)*/
        if (user.getDocument() != null) {
            credentialClient.delete(id);
        }
    }

    private UserEntity find(String id) {
        return userRepository.findByPublicId(id).orElseThrow(() -> new ApiException(ApiError.USER_NOT_FOUND));
    }

    /**
     * Spec 002, B5: the email of a self signed-up customer (has a CPF) is the login of its credential in
     * CINEGATE-AUTHORIZATOR and was verified by the account flow (spec 015); changing it here would leave the
     * credential with the old email and skip the verification.
     */
    private static void ensureCustomerEmailIsKept(UserEntity user, String requestedEmail) {
        if (user.getDocument() != null && !UserMapper.normalizeEmail(requestedEmail).equals(user.getEmail())) {
            throw new ApiException(ApiError.CUSTOMER_EMAIL_LOCKED);
        }
    }

    private void ensureEmailIsFree(String email, Long currentUserId) {
        Optional<UserEntity> existing = userRepository.findByEmail(UserMapper.normalizeEmail(email));
        if (existing.isPresent() && !existing.get().getId().equals(currentUserId)) {
            throw new ApiException(ApiError.EMAIL_ALREADY_EXISTS);
        }
    }

    private UserEntity save(UserEntity entity) {
        try {
            return userRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            /*concurrent registration with the same email (unique key uk_users_email)*/
            throw new ApiException(ApiError.EMAIL_ALREADY_EXISTS);
        }
    }
}
