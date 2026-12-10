package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "PIX Payment Request")
public class PixPaymentRequestDto {

    @Schema(description = "PIX \"copia e cola\"", example = "PIX-PARTNER-SIM|<chargeId>|50.00", required = true)
    @NotBlank
    @Size(max = 200)
    private String pixCode;

    @Schema(description = "Password of the account (confirms the payment)", example = "123456", required = true)
    @NotBlank
    @Size(max = 64)
    private String password;

    @Override
    public String toString() {
        return "PixPaymentRequestDto(pixCode=" + pixCode + ")";
    }
}
