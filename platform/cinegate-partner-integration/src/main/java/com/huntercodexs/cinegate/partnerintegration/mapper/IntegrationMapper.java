package com.huntercodexs.cinegate.partnerintegration.mapper;

import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.domain.Reservation;
import com.huntercodexs.cinegate.partnerintegration.domain.Showtime;
import com.huntercodexs.cinegate.partnerintegration.dto.PartnerDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ReservationDto;
import com.huntercodexs.cinegate.partnerintegration.dto.SeatDto;
import com.huntercodexs.cinegate.partnerintegration.dto.TicketTypeDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ShowtimeDetailDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ShowtimeDto;

import java.util.stream.Collectors;

public final class IntegrationMapper {

    private IntegrationMapper() {
    }

    public static PartnerDto toPartner(PartnerEntity entity) {
        return new PartnerDto(entity.getPublicId(), entity.getCode(), entity.getName());
    }

    public static ShowtimeDto toShowtime(Showtime showtime) {
        return fill(new ShowtimeDto(), showtime);
    }

    public static ShowtimeDetailDto toShowtimeDetail(Showtime showtime) {
        ShowtimeDetailDto dto = fill(new ShowtimeDetailDto(), showtime);
        dto.setSeats(showtime.getSeats().stream()
                .map(seat -> new SeatDto(seat.getCode().value(), seat.getStatus().name(), seat.getKind().name()))
                .collect(Collectors.toList()));
        return dto;
    }

    public static ReservationDto toReservation(Reservation reservation) {
        ReservationDto dto = new ReservationDto();
        dto.setCode(reservation.getCode().value());
        dto.setShowtimeId(reservation.getShowtimeId().value());
        dto.setSeats(reservation.getSeats().values());
        dto.setStatus(reservation.getStatus().name());
        dto.setExpiresAt(reservation.getExpiresAt());
        return dto;
    }

    private static <T extends ShowtimeDto> T fill(T dto, Showtime showtime) {
        dto.setId(showtime.getId().value());
        dto.setMovieTitle(showtime.getMovieTitle());
        dto.setRoom(showtime.getRoom());
        dto.setStartsAt(showtime.getStartsAt());
        dto.setPrice(showtime.getPrice().amount());
        dto.setTicketTypes(showtime.getTicketTypes().stream()
                .map(type -> new TicketTypeDto(type.getCode().value(), type.getLabel(), type.getPrice().amount()))
                .collect(Collectors.toList()));
        return dto;
    }
}
