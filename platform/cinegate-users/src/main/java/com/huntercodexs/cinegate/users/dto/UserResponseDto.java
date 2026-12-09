package com.huntercodexs.cinegate.users.dto;

import com.huntercodexs.cinegate.users.domain.AccountStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "User Response")
public class UserResponseDto {
    @Schema(description = "Public id (UUID, spec 025)")
    private String id;
    private String name;
    private String email;
    private String phone;
    private LocalDate birthDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @Schema(description = "Account status (spec 015): ACTIVE, or PENDING_VERIFICATION after a self sign-up")
    private AccountStatus status;
    @Schema(description = "CPF, masked (spec 016); null when the user has no CPF (operator CRUD users)",
            example = "***.982.247-**")
    private String document;

    @Schema(description = "Spec 017: new e-mail waiting for the confirmation (null when there is none)")
    private String pendingEmail;
}
