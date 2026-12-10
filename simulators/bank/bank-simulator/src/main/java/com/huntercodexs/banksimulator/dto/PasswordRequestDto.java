package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** Confirmation with the password of the account. */
@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Password Confirmation")
public class PasswordRequestDto {
    @Schema(example = "123456", required = true)
    @NotBlank
    @Size(max = 64)
    private String password;

    @Override
    public String toString() {
        return "PasswordRequestDto()";
    }
}
