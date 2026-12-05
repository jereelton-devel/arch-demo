package com.huntercodexs.cinegate.partnersimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.Size;
import java.util.List;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Box Office Sale Request")
public class BoxOfficeSaleRequestDto {

    @Schema(description = "Seats sold at the box office", example = "[\"C3\", \"C4\"]", required = true)
    @NotEmpty
    @Size(max = 10)
    private List<String> seats;
}
