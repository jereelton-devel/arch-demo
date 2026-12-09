package com.huntercodexs.cinegate.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.*;

/*Spec 017. No toString: the passwords must never reach the logs*/
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Password Change Request")
public class PasswordChangeRequestDto {

    @Schema(description = "Current password", required = true)
    @NotBlank
    @Size(max = 72)
    private String currentPassword;

    @Schema(description = "New password: 8 to 72 characters, with letters and digits", example = "newSecret456", required = true)
    @NotNull
    @Size(min = 8, max = 72)
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$")
    private String newPassword;
}
