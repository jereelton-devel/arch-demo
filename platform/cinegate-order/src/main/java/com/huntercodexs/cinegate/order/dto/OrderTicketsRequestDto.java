package com.huntercodexs.cinegate.order.dto;

import com.huntercodexs.cinegate.order.domain.TicketTypeCode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.Valid;
import javax.validation.constraints.*;
import java.util.List;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Order Tickets Request", description = "Ticket type of every seat of the order")
public class OrderTicketsRequestDto {

    @Schema(description = "Number of tickets: must be the number of seats of the order", example = "2", required = true)
    @NotNull
    @Positive
    @Max(10)
    private Integer quantity;

    @Schema(required = true)
    @NotEmpty
    @Size(max = 10)
    @Valid
    private List<Item> items;

    @Getter
    @Setter
    @ToString
    @NoArgsConstructor
    @Schema(name = "Order Ticket Choice")
    public static class Item {

        @Schema(example = "F7", required = true)
        @NotBlank
        private String seat;

        @Schema(example = "MEIA_ESTUDANTE", required = true)
        @NotBlank
        @Pattern(regexp = TicketTypeCode.FORMAT)
        private String ticketType;
    }
}
