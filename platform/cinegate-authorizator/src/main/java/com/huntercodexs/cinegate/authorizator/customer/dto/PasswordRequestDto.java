package com.huntercodexs.cinegate.authorizator.customer.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/*New password of a customer (spec 017). No toString: the password must never reach the logs*/
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PasswordRequestDto {

    /*Same policy of the sign-up: 8 to 72 characters (BCrypt limit), letters and digits*/
    @NotBlank
    @Size(min = 8, max = 72)
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$")
    private String password;
}
