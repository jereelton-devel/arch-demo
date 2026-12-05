package com.huntercodexs.cinegate.mailer.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Message Request", description = "Email sent to the address registered in CINEGATE-USERS")
public class MessageRequestDto {

    @Schema(description = "User id (CINEGATE-USERS)", example = "1", required = true)
    @NotNull
    private Long userId;

    @Schema(description = "Subject", example = "Bem-vindo(a)!", required = true)
    @NotBlank
    @Size(max = 200)
    private String subject;

    @Schema(description = "Plain text body", example = "Seu cadastro foi realizado com sucesso.", required = true)
    @NotBlank
    @Size(max = 10000)
    private String body;
}
