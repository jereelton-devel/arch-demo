package com.huntercodexs.archdemo.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Terms of Use")
public class TermsDto {

    @Schema(description = "Version to send as acceptedTermsVersion on sign-up", example = "1.0")
    private String version;

    @Schema(description = "Terms text (markdown)")
    private String content;
}
