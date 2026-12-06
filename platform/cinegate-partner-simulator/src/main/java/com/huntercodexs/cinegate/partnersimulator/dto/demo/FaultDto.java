package com.huntercodexs.cinegate.partnersimulator.dto.demo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.huntercodexs.cinegate.partnersimulator.demo.Fault;
import com.huntercodexs.cinegate.partnersimulator.demo.FaultMode;
import com.huntercodexs.cinegate.partnersimulator.demo.FaultOperation;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotNull;

@Getter
@Setter
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Fault", description = "Injected fault: one per operation (a new one replaces the previous)")
public class FaultDto {

    @Schema(required = true, example = "RESERVE")
    @NotNull
    private FaultOperation operation;

    @Schema(required = true, example = "ERROR")
    @NotNull
    private FaultMode mode;

    @Schema(description = "DELAY: wait before answering (ms, up to 60000)", example = "12000")
    private Long delayMs;

    @Schema(description = "ERROR: HTTP status answered (500)", example = "503")
    private Integer status;

    @Schema(description = "Number of calls that fail (null = until removed); in the answer, the remaining calls",
            example = "1")
    private Integer times;

    public Fault toFault() {
        return Fault.of(operation, mode, delayMs, status, times);
    }

    public static FaultDto of(Fault fault) {
        FaultDto dto = new FaultDto();
        dto.operation = fault.operation();
        dto.mode = fault.mode();
        dto.delayMs = fault.mode() == FaultMode.DELAY ? fault.delayMs() : null;
        dto.status = fault.mode() == FaultMode.ERROR ? fault.status().value() : null;
        dto.times = fault.remaining();
        return dto;
    }
}
