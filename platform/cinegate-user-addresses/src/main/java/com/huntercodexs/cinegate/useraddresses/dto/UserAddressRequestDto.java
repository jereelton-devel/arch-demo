package com.huntercodexs.cinegate.useraddresses.dto;

import com.huntercodexs.cinegate.useraddresses.domain.PublicId;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "User Address Request",
        description = "Street, neighborhood, city and state are filled from the postal code (CINEGATE-POSTAL-CODE)")
public class UserAddressRequestDto {

    @Schema(description = "Public id of the user (CINEGATE-USERS, UUID)", example = "3f2b8c1e-5d4a-4b6f-9e21-7c0d8a9b1f34",
            required = true)
    @NotNull
    @Pattern(regexp = PublicId.PATTERN)
    private String userId;

    @Schema(description = "Postal code (CEP), with or without hyphen", example = "12090-002", required = true)
    @NotBlank
    @Pattern(regexp = "\\d{5}-?\\d{3}")
    private String postalCode;

    @Schema(description = "House/building number", example = "100", required = true)
    @NotBlank
    @Size(max = 20)
    private String number;

    @Schema(description = "Complement", example = "Apto 12")
    @Size(max = 120)
    private String complement;
}
