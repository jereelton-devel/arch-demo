package com.huntercodexs.cinegate.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.*;

/*Spec 017. No toString: the token must never reach the logs*/
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Email Confirmation Request")
public class EmailConfirmationRequestDto {

    @Schema(description = "Token received by email (link or code)", required = true)
    @NotBlank
    @Size(max = 100)
    private String token;
}
