package com.huntercodexs.cinegate.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.*;

/*Spec 017. No toString: token and password must never reach the logs*/
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Password Reset Request")
public class PasswordResetRequestDto {

    @Schema(description = "Token received by email (link or code)", required = true)
    @NotBlank
    @Size(max = 100)
    private String token;

    @Schema(description = "New password: 8 to 72 characters, with letters and digits", example = "newSecret456", required = true)
    @NotNull
    @Size(min = 8, max = 72)
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$")
    private String newPassword;
}
