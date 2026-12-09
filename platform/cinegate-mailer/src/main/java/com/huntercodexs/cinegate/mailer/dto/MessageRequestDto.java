package com.huntercodexs.cinegate.mailer.dto;

import com.huntercodexs.cinegate.mailer.domain.PublicId;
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
@Schema(name = "Message Request", description = "Email sent to the address registered in CINEGATE-USERS")
public class MessageRequestDto {

    @Schema(description = "Public id of the user (CINEGATE-USERS, UUID)", example = "3f2b8c1e-5d4a-4b6f-9e21-7c0d8a9b1f34",
            required = true)
    @NotNull
    @Pattern(regexp = PublicId.PATTERN)
    private String userId;

    @Schema(description = "Subject", example = "Bem-vindo(a)!", required = true)
    @NotBlank
    @Size(max = 200)
    private String subject;

    @Schema(description = "Plain text body", example = "Seu cadastro foi realizado com sucesso.", required = true)
    @NotBlank
    @Size(max = 10000)
    private String body;

    @Schema(description = "Address of the user that receives the message: ACCOUNT_EMAIL (default) or PENDING_EMAIL, "
            + "the new e-mail waiting for confirmation (spec 017)", example = "ACCOUNT_EMAIL")
    private MessageRecipient recipient;
}
