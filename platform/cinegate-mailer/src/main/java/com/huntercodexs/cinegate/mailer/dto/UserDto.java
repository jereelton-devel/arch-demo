package com.huntercodexs.cinegate.mailer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Fields used from CINEGATE-USERS GET /users/{id}.
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserDto {
    private String id;
    private String name;
    private String email;
    /*spec 017: new e-mail waiting for confirmation, or null*/
    private String pendingEmail;
}
