package com.huntercodexs.cinegate.useraddresses.mapper;

import com.huntercodexs.cinegate.useraddresses.database.model.UserAddressEntity;
import com.huntercodexs.cinegate.useraddresses.dto.CepResponseDto;
import com.huntercodexs.cinegate.useraddresses.dto.UserAddressRequestDto;
import com.huntercodexs.cinegate.useraddresses.dto.UserAddressResponseDto;

public final class UserAddressMapper {

    private UserAddressMapper() {
    }

    public static String normalizePostalCode(String postalCode) {
        return postalCode == null ? null : postalCode.replace("-", "").trim();
    }

    public static UserAddressEntity toEntity(UserAddressRequestDto request, CepResponseDto cep) {
        UserAddressEntity entity = new UserAddressEntity();
        entity.setUserId(request.getUserId());
        entity.setPostalCode(normalizePostalCode(request.getPostalCode()));
        entity.setNumber(request.getNumber().trim());
        entity.setComplement(request.getComplement());
        entity.setStreet(cep.getLogradouro());
        entity.setNeighborhood(cep.getBairro());
        entity.setCity(cep.getLocalidade());
        entity.setState(cep.getUf());
        return entity;
    }

    public static UserAddressResponseDto toResponse(UserAddressEntity entity) {
        UserAddressResponseDto response = new UserAddressResponseDto();
        response.setId(entity.getPublicId());
        response.setUserId(entity.getUserId());
        response.setPostalCode(entity.getPostalCode());
        response.setStreet(entity.getStreet());
        response.setNumber(entity.getNumber());
        response.setComplement(entity.getComplement());
        response.setNeighborhood(entity.getNeighborhood());
        response.setCity(entity.getCity());
        response.setState(entity.getState());
        response.setCreatedAt(entity.getCreatedAt());
        return response;
    }
}
