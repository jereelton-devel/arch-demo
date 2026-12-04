package com.huntercodexs.archdemo.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotNull;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Simulate PIX Request")
public class SimulatePixRequestDto {

    @Schema(description = "true: the customer paid the PIX; false: the acquirer refused it", example = "true",
            required = true)
    @NotNull
    private Boolean approve;
}
