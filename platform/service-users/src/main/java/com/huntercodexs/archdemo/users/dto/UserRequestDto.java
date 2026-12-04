package com.huntercodexs.archdemo.users.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.*;
import java.time.LocalDate;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "User Request", description = "Basic personal data")
public class UserRequestDto {

    @Schema(description = "Full name", example = "Maria da Silva", required = true)
    @NotBlank
    @Size(max = 120)
    private String name;

    @Schema(description = "Email (unique)", example = "maria.silva@example.com", required = true)
    @NotBlank
    @Email
    @Size(max = 160)
    private String email;

    @Schema(description = "Phone (digits only, with area code)", example = "12999998888")
    @Pattern(regexp = "\\d{10,15}")
    private String phone;

    @Schema(description = "Birth date (yyyy-MM-dd)", example = "1990-05-20")
    @Past
    private LocalDate birthDate;
}
