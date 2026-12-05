package com.huntercodexs.cinegate.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/*No toString: the token must never reach the logs*/
@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Verification Request")
public class VerificationRequestDto {

    @Schema(description = "Token received by email", required = true)
    @NotBlank
    @Size(max = 100)
    private String token;
}
