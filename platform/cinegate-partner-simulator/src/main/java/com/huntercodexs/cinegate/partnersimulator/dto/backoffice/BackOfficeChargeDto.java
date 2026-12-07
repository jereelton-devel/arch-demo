package com.huntercodexs.cinegate.partnersimulator.dto.backoffice;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.huntercodexs.cinegate.partnersimulator.dto.ChargeDto;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

/** A charge in the partner back-office (spec 034): the charge plus what it pays. */
@Getter
@Setter
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Back-office Charge")
public class BackOfficeChargeDto extends ChargeDto {

    private Long showtimeId;
    private String movieTitle;
    private List<String> seats;
    private LocalDateTime createdAt;
}
