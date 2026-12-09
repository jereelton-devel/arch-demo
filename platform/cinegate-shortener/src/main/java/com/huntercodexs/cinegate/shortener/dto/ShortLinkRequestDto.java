package com.huntercodexs.cinegate.shortener.dto;

import com.huntercodexs.cinegate.shortener.domain.TargetUrl;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Short Link Request", description = "Target and validity of a new short link")
public class ShortLinkRequestDto {

    @NotBlank
    @Size(max = TargetUrl.MAX_LENGTH)
    @Schema(description = "Absolute http/https URL of an allowed origin (shortener.allowed-target-origins)",
            example = "http://localhost:4200/account/verify?token=abc")
    private String targetUrl;

    @NotNull
    @Schema(description = "Validity in seconds (between shortener.min-ttl-seconds and shortener.max-ttl-days)",
            example = "86400")
    private Long ttlSeconds;
}
