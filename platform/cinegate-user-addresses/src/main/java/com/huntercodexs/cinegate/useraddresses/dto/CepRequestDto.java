package com.huntercodexs.cinegate.useraddresses.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request body of CINEGATE-POSTAL-CODE POST /huntercodexs/api/v1/cinegate/address (sync: empty webhook).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CepRequestDto {
    private String rulesCode;
    private String postalCode;
    private String webhook;
}
