package com.huntercodexs.cinegate.partnersimulator.dto.backoffice;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.huntercodexs.cinegate.partnersimulator.dto.ChargeDto;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

/** A reservation in the partner back-office (spec 034), with its charge when there is one. */
@Getter
@Setter
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Back-office Reservation")
public class BackOfficeReservationDto {

    private String code;
    private Long showtimeId;
    private String movieTitle;
    private List<String> seats;
    private String status;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private ChargeDto charge;
}
