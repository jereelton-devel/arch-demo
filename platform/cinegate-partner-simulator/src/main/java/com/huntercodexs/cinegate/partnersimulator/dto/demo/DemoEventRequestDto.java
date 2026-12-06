package com.huntercodexs.cinegate.partnersimulator.dto.demo;

import com.huntercodexs.cinegate.partnersimulator.domain.PartnerEventType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Demo Event Request", description = "Event sent once and synchronously to the platform webhook")
public class DemoEventRequestDto {

    @Schema(description = "Event id (new UUID when absent); repeat one to test the deduplication",
            example = "demo-event-1")
    @Pattern(regexp = "[A-Za-z0-9-]{1,64}")
    private String eventId;

    @Schema(required = true, example = "RESERVATION_RELEASED")
    @NotNull
    private PartnerEventType type;

    @Schema(required = true, example = "1")
    @NotNull
    private Long showtimeId;

    @Schema(example = "3f1c...")
    @Size(max = 64)
    private String reservationCode;

    @Schema(example = "[\"C3\"]")
    @Size(max = 10)
    private List<String> seats;

    @Schema(description = "When it happened, ISO-8601 UTC (now); an old value simulates an event out of order",
            example = "2026-12-03T12:00:00Z")
    private String occurredAt;

    @Schema(description = "false = signed with a wrong secret (true)", example = "true")
    private Boolean validSignature;

    @Schema(description = "Seconds added to X-Timestamp; beyond the platform window (300 s) the event is refused (0)",
            example = "-900")
    private Long timestampSkewSeconds;
}
