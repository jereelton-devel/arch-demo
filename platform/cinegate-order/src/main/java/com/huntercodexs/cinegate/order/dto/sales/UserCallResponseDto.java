package com.huntercodexs.cinegate.order.dto.sales;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Part of GET /users/{id} of CINEGATE-USERS used here: the name and the masked CPF (spec 016). Never the complete CPF.
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserCallResponseDto {
    private String id;
    private String name;
    private String document;

    @Override
    public String toString() {
        return "UserCallResponseDto(id=" + id + ")";
    }
}
