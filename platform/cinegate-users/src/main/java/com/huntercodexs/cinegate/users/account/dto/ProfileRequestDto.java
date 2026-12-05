package com.huntercodexs.cinegate.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Past;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.time.LocalDate;

/*Profile of the logged customer: email and CPF do not change here*/
@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Profile Request")
public class ProfileRequestDto {

    @Schema(description = "Full name", example = "Maria da Silva", required = true)
    @NotBlank
    @Size(max = 120)
    private String name;

    @Schema(description = "Phone (digits only, with area code)", example = "12999998888")
    @Pattern(regexp = "\\d{10,15}")
    private String phone;

    @Schema(description = "Birth date (yyyy-MM-dd)", example = "1990-05-20")
    @Past
    private LocalDate birthDate;
}
