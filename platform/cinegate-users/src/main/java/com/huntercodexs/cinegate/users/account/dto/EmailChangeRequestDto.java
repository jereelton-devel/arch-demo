package com.huntercodexs.cinegate.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.*;

/*Spec 017. No toString: the password must never reach the logs*/
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Email Change Request")
public class EmailChangeRequestDto {

    @Schema(description = "New email (login and contact after the confirmation)", example = "maria.nova@example.com", required = true)
    @NotBlank
    @Email
    @Size(max = 160)
    private String newEmail;

    @Schema(description = "Current password", required = true)
    @NotBlank
    @Size(max = 72)
    private String currentPassword;
}
