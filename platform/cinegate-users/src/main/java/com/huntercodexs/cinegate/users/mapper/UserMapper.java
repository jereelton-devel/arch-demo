package com.huntercodexs.cinegate.users.mapper;

import com.huntercodexs.cinegate.users.database.model.UserEntity;
import com.huntercodexs.cinegate.users.dto.UserRequestDto;
import com.huntercodexs.cinegate.users.dto.UserResponseDto;

public final class UserMapper {

    private UserMapper() {
    }

    public static void copyToEntity(UserRequestDto request, UserEntity entity) {
        entity.setName(request.getName().trim());
        entity.setEmail(normalizeEmail(request.getEmail()));
        entity.setPhone(request.getPhone());
        entity.setBirthDate(request.getBirthDate());
    }

    public static UserResponseDto toResponse(UserEntity entity) {
        UserResponseDto response = new UserResponseDto();
        response.setId(entity.getPublicId());
        response.setName(entity.getName());
        response.setEmail(entity.getEmail());
        response.setPhone(entity.getPhone());
        response.setBirthDate(entity.getBirthDate());
        response.setCreatedAt(entity.getCreatedAt());
        response.setUpdatedAt(entity.getUpdatedAt());
        response.setStatus(entity.getStatus());
        response.setDocument(entity.getDocument() == null ? null : entity.getDocument().masked());
        response.setPendingEmail(entity.getPendingEmail());
        return response;
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }
}
