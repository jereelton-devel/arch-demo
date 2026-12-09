package com.huntercodexs.cinegate.users.account.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.*;

/*Spec 017: e-mail of the account after the confirmation*/
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Email")
public class EmailDto {

    @Schema(description = "Email of the account (the login)", example = "maria.nova@example.com")
    private String email;
}
