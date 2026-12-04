package com.huntercodexs.archdemo.useraddresses.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request body of SERVICE-POSTAL-CODE POST /huntercodexs/arch-demo/service-postal-code/api/address (sync: empty webhook).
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
