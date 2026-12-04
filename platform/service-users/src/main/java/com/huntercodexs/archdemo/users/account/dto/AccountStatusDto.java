package com.huntercodexs.archdemo.users.account.dto;

import com.huntercodexs.archdemo.users.domain.AccountStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Account Status")
public class AccountStatusDto {
    private Long userId;
    private String email;
    private AccountStatus status;
}
