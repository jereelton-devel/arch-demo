package com.huntercodexs.cinegate.partnersimulator.config.error;

import com.fasterxml.jackson.annotation.JsonInclude;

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
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiErrorDto {
    private int errorCode;
    private String message;
    @Schema(description = "Why a debit card was declined (9027, spec 043)", allowableValues = {"CARD_NOT_ACCEPTED",
            "INVALID_CARD", "CARD_BLOCKED", "CARD_EXPIRED", "WRONG_CVV", "INSUFFICIENT_BALANCE", "ACCOUNT_LOCKED",
            "DECLINED"})
    private String reason;

    public ApiErrorDto(int errorCode, String message) {
        this(errorCode, message, null);
    }
}
