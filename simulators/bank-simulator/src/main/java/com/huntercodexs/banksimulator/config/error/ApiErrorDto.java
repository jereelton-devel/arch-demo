package com.huntercodexs.banksimulator.config.error;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Error body: {"errorCode": 14013, "message": "..."}. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Error")
public class ApiErrorDto {
    private int errorCode;
    private String message;
}
