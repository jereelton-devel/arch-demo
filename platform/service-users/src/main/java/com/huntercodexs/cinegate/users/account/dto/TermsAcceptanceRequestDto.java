package com.huntercodexs.cinegate.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Terms Acceptance")
public class TermsAcceptanceRequestDto {

    @Schema(description = "Version in force (GET /accounts/terms)", example = "1.1", required = true)
    @NotBlank
    @Size(max = 20)
    private String acceptedTermsVersion;
}
