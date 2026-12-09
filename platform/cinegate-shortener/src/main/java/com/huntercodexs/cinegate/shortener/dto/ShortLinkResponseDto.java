package com.huntercodexs.cinegate.shortener.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/*the target is not returned: the caller already has it, and it only leaves the service by the redirect*/
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Short Link", description = "Short link created (the target is not returned)")
public class ShortLinkResponseDto {

    @Schema(example = "Ab3dE6gH9jK2")
    private String code;

    @Schema(example = "http://localhost:33001/s/Ab3dE6gH9jK2")
    private String shortUrl;

    @Schema(description = "UTC", example = "2026-12-10T15:00:00")
    private LocalDateTime expiresAt;
}
