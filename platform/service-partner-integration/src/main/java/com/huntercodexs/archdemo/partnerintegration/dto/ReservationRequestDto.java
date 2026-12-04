package com.huntercodexs.archdemo.partnerintegration.dto;

import com.huntercodexs.archdemo.partnerintegration.domain.ShowtimeId;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.util.List;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Reservation Request")
public class ReservationRequestDto {

    @Schema(description = "Showtime id in the partner system", example = "1", required = true)
    @NotBlank
    @Pattern(regexp = ShowtimeId.FORMAT)
    private String showtimeId;

    @Schema(description = "Seat codes (row + number)", example = "[\"F7\", \"F8\"]", required = true)
    @NotEmpty
    @Size(max = 10)
    private List<String> seats;
}
