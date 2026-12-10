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
@Schema(name = "Login")
public class LoginRequestDto {

    @Schema(example = "0001", required = true)
    @NotBlank
    @Size(max = 4)
    private String branch;

    @Schema(example = "12345-6", required = true)
    @NotBlank
    @Size(max = 10)
    private String account;

    @Schema(example = "123456", required = true)
    @NotBlank
    @Size(max = 64)
    private String password;

    @Override
    public String toString() {
        return "LoginRequestDto(branch=" + branch + ", account=" + account + ")";
    }
}
