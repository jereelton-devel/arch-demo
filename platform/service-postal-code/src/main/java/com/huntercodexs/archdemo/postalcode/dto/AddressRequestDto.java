package com.huntercodexs.archdemo.postalcode.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Schema(description = "This object refers to Address Request", name = "Address Request")
public class AddressRequestDto {

    @Schema(
            description = "Rules code to access rules server according with the rules defined.",
            example = "XYZ12345",
            required = true)
    @NotNull @NotEmpty @NotBlank
    String rulesCode;

    @Schema(
            description = "Postal code number (8 digits, optional \"-\": 12090002 or 12090-002).",
            example = "12090002",
            required = true)
    @NotNull @NotEmpty @NotBlank
    /*spec 002, B6: the postal code goes into the ViaCEP URL: only 8 digits (optional "-") are accepted*/
    @Pattern(regexp = "\\d{5}-?\\d{3}")
    String postalCode;

    @Schema(
            description = "Webhook callback.",
            example = "http://api.sample.com/receptor",
            required = false)
    String webhook;
}
