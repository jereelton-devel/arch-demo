package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Account")
public class AccountDto {
    private String holderName;
    private String branch;
    private String account;
    private BigDecimal balance;
}
