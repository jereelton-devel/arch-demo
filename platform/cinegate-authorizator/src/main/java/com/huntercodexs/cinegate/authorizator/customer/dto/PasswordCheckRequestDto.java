package com.huntercodexs.cinegate.authorizator.customer.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/*Password to check (spec 017): any value up to the BCrypt limit. No toString: never in the logs*/
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PasswordCheckRequestDto {

    @NotBlank
    @Size(max = 72)
    private String password;
}
