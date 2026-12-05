package com.huntercodexs.cinegate.authorizator.customer.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.*;

/*No toString: the password must never reach the logs*/
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CustomerCredentialRequestDto {

    @NotNull
    @Positive
    private Long userId;

    @NotBlank
    @Email
    @Size(max = 160)
    private String email;

    /*Same policy checked by CINEGATE-USERS: 8 to 72 characters (BCrypt limit), letters and digits*/
    @NotBlank
    @Size(min = 8, max = 72)
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$")
    private String password;
}
