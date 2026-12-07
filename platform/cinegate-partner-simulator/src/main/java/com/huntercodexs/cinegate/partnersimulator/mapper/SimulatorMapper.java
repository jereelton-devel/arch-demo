package com.huntercodexs.cinegate.partnersimulator.mapper;

import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeMethod;
import com.huntercodexs.cinegate.partnersimulator.dto.ChargeDto;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.dto.*;

import java.util.stream.Collectors;

public final class SimulatorMapper {

    private SimulatorMapper() {
    }

    public static ShowtimeDto toShowtime(ShowtimeEntity entity) {
        return fill(new ShowtimeDto(), entity);
    }

    public static ShowtimeDetailDto toShowtimeDetail(ShowtimeEntity entity) {
        ShowtimeDetailDto dto = fill(new ShowtimeDetailDto(), entity);
        dto.setSeats(entity.getSeats().stream()
                .map(seat -> new SeatDto(seat.getCode().value(), seat.getStatus().name(), seat.getKind().name()))
                .collect(Collectors.toList()));
        return dto;
    }

    public static ReservationDto toReservation(ReservationEntity entity) {
        ReservationDto dto = new ReservationDto();
        dto.setCode(entity.getCode().value());
        dto.setShowtimeId(entity.getShowtime().getId());
        dto.setSeats(entity.getSeats().values());
        dto.setStatus(entity.getStatus().name());
        dto.setExpiresAt(entity.getExpiresAt());
        return dto;
    }

    public static ChargeDto toCharge(ChargeEntity entity, String checkoutBaseUrl) {
        ChargeDto dto = new ChargeDto();
        dto.setChargeId(entity.getChargeId());
        dto.setReservationCode(entity.getReservation().getCode().value());
        dto.setMethod(entity.getMethod().name());
        dto.setAmount(entity.getAmount().amount());
        dto.setStatus(entity.getStatus().name());
        if (entity.getMethod() == ChargeMethod.CREDIT_CARD) {
            dto.setCheckoutUrl(checkoutBaseUrl + "/" + entity.getChargeId() + "/pay");
        } else {
            dto.setPixQrCode(pixPayload(entity));
        }
        dto.setExpiresAt(entity.getExpiresAt());
        dto.setTransactionId(entity.getTransactionId());
        dto.setPaidAt(entity.getPaidAt());
        dto.setRefundedAt(entity.getRefundedAt());
        dto.setInvoiceNumber(entity.getInvoiceNumber());
        dto.setInvoiceCanceledAt(entity.getInvoiceCanceledAt());
        return dto;
    }

    /*simulated PIX "copia e cola" of the partner (not a real EMV payload)*/
    static String pixPayload(ChargeEntity entity) {
        return "PIX-PARTNER-SIM|" + entity.getChargeId() + "|" + entity.getAmount().amount().toPlainString();
    }

    private static <T extends ShowtimeDto> T fill(T dto, ShowtimeEntity entity) {
        dto.setId(entity.getId());
        dto.setMovieTitle(entity.getMovieTitle());
        dto.setRoom(entity.getRoom());
        dto.setStartsAt(entity.getStartsAt());
        dto.setEndsAt(entity.getEndsAt());
        dto.setPrice(entity.getPrice().amount());
        dto.setStatus(entity.getStatus().name());
        dto.setTicketTypes(entity.getTicketTypes().stream()
                .map(type -> new TicketTypeDto(type.getCode().value(), type.getLabel(), type.getPrice().amount()))
                .collect(Collectors.toList()));
        return dto;
    }
}
