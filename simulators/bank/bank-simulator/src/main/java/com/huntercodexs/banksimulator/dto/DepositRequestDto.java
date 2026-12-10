package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Demo Deposit")
public class DepositRequestDto {
    @Schema(example = "500.00", required = true)
    @NotNull
    private BigDecimal amount;
}
