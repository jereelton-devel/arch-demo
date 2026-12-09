package com.huntercodexs.cinegate.users.account.dto;

import com.huntercodexs.cinegate.users.domain.AccountStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Account", description = "Data of the logged customer (no password)")
public class AccountDto {
    private String userId;
    private String name;
    private String email;
    private String phone;
    private LocalDate birthDate;
    @Schema(description = "CPF, masked", example = "***.982.247-**")
    private String document;
    private AccountStatus status;
    private String termsVersion;
    @Schema(description = "Spec 016: true when a newer version of the terms is in force (GET /accounts/terms); the "
            + "customer keeps buying and may accept it with POST /accounts/me/terms")
    private boolean termsUpdateAvailable;
    private LocalDateTime emailVerifiedAt;
    @Schema(description = "Spec 017: new e-mail waiting for the confirmation (null when there is none)",
            example = "maria.nova@example.com")
    private String pendingEmail;
}
