package com.huntercodexs.cinegate.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.*;

/*Spec 017*/
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Forgot Password Request")
public class ForgotPasswordRequestDto {

    @Schema(description = "Email of the account", example = "maria.silva@example.com", required = true)
    @NotBlank
    @Email
    @Size(max = 160)
    private String email;
}
