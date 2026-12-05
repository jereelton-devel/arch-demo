package com.huntercodexs.cinegate.partnerintegration.config.error;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Error body, same format used by CINEGATE-POSTAL-CODE: {"errorCode": 0, "message": "..."}
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Error")
public class ApiErrorDto {
    private int errorCode;
    private String message;
}
