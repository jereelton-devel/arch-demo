package com.huntercodexs.archdemo.users.mapper;

import com.huntercodexs.archdemo.users.database.model.UserEntity;
import com.huntercodexs.archdemo.users.dto.UserRequestDto;
import com.huntercodexs.archdemo.users.dto.UserResponseDto;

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
        response.setId(entity.getId());
        response.setName(entity.getName());
        response.setEmail(entity.getEmail());
        response.setPhone(entity.getPhone());
        response.setBirthDate(entity.getBirthDate());
        response.setCreatedAt(entity.getCreatedAt());
        response.setUpdatedAt(entity.getUpdatedAt());
        response.setStatus(entity.getStatus());
        return response;
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }
}
