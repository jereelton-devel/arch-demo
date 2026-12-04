package com.huntercodexs.cinegate.authorizator.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Error body of the internal routes: {"errorCode": 0, "message": "..."}
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ApiErrorDto {
    private int errorCode;
    private String message;
}
