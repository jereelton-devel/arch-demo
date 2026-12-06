package com.huntercodexs.cinegate.authorizator.customer.dto;

import com.huntercodexs.cinegate.authorizator.customer.model.CustomerCredentialEntity;
import com.huntercodexs.cinegate.authorizator.customer.model.CustomerStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class CustomerCredentialResponseDto {

    private String userId;
    private String email;
    private CustomerStatus status;

    public static CustomerCredentialResponseDto of(CustomerCredentialEntity entity) {
        return new CustomerCredentialResponseDto(entity.getUserId(), entity.getEmail(), entity.getStatus());
    }
}
