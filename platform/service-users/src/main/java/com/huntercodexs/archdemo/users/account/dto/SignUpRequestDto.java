package com.huntercodexs.archdemo.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.*;
import java.time.LocalDate;

/*No toString: the password must never reach the logs*/
@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Sign-up Request", description = "Customer self sign-up (spec 015)")
public class SignUpRequestDto {

    @Schema(description = "Full name", example = "Maria da Silva", required = true)
    @NotBlank
    @Size(max = 120)
    private String name;

    @Schema(description = "Email (unique; login)", example = "maria.silva@example.com", required = true)
    @NotBlank
    @Email
    @Size(max = 160)
    private String email;

    @Schema(description = "Password: 8 to 72 characters, with letters and digits", example = "secret123", required = true)
    @NotNull
    @Size(min = 8, max = 72)
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$")
    private String password;

    @Schema(description = "CPF, with or without punctuation (unique)", example = "529.982.247-25", required = true)
    @NotBlank
    private String document;

    @Schema(description = "Phone (digits only, with area code)", example = "12999998888")
    @Pattern(regexp = "\\d{10,15}")
    private String phone;

    @Schema(description = "Birth date (yyyy-MM-dd)", example = "1990-05-20")
    @Past
    private LocalDate birthDate;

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

    @Schema(description = "Version of the terms of use accepted (GET /accounts/terms)", example = "1.0", required = true)
    @NotBlank
    @Size(max = 20)
    private String acceptedTermsVersion;
}
