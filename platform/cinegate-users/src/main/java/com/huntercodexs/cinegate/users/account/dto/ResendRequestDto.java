package com.huntercodexs.cinegate.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Verification Resend Request")
public class ResendRequestDto {

    @Schema(description = "Email of the pending account", example = "maria.silva@example.com", required = true)
    @NotBlank
    @Email
    @Size(max = 160)
    private String email;
}
