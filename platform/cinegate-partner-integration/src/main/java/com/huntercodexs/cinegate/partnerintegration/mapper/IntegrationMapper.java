package com.huntercodexs.cinegate.partnerintegration.mapper;

import com.huntercodexs.cinegate.partnerintegration.domain.CinemaAddress;
import com.huntercodexs.cinegate.partnerintegration.dto.PartnerAddressDto;
import com.huntercodexs.cinegate.partnerintegration.domain.Charge;
import com.huntercodexs.cinegate.partnerintegration.dto.ChargeDto;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.domain.Reservation;
import com.huntercodexs.cinegate.partnerintegration.domain.MovieDetails;
import com.huntercodexs.cinegate.partnerintegration.domain.Showtime;
import com.huntercodexs.cinegate.partnerintegration.dto.MovieDto;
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
        CinemaAddress address = entity.getAddress();
        return new PartnerDto(entity.getPublicId(), entity.getCode(), entity.getName(), address == null ? null
                : new PartnerAddressDto(address.getPostalCode(), address.getStreet(), address.getNumber(),
                address.getDistrict(), address.getCity(), address.getState()));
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

    public static ChargeDto toCharge(Charge charge) {
        ChargeDto dto = new ChargeDto();
        dto.setChargeId(charge.getChargeId());
        dto.setReservationCode(charge.getReservationCode().value());
        dto.setMethod(charge.getMethod().name());
        dto.setAmount(charge.getAmount().amount());
        dto.setStatus(charge.getStatus().name());
        dto.setCheckoutUrl(charge.getCheckoutUrl());
        dto.setPixQrCode(charge.getPixQrCode());
        dto.setExpiresAt(charge.getExpiresAt());
        dto.setTransactionId(charge.getTransactionId());
        dto.setPaidAt(charge.getPaidAt());
        dto.setRefundedAt(charge.getRefundedAt());
        dto.setInvoiceNumber(charge.getInvoiceNumber());
        dto.setInvoiceCanceledAt(charge.getInvoiceCanceledAt());
        return dto;
    }

    /** Spec 036, R14: the movie sheet (null = none). */
    public static MovieDto toMovie(MovieDetails movie) {
        if (movie == null) {
            return null;
        }
        MovieDto dto = new MovieDto();
        dto.setOriginalTitle(movie.getOriginalTitle());
        dto.setSynopsis(movie.getSynopsis());
        dto.setAgeRating(movie.getAgeRating());
        dto.setContentDescriptors(movie.getContentDescriptors());
        dto.setGenres(movie.getGenres());
        dto.setDirector(movie.getDirector());
        dto.setCast(movie.getCast());
        dto.setCountry(movie.getCountry());
        dto.setReleaseYear(movie.getReleaseYear());
        dto.setDistributor(movie.getDistributor());
        dto.setTrailerUrl(movie.getTrailerUrl());
        return dto;
    }

    private static <T extends ShowtimeDto> T fill(T dto, Showtime showtime) {
        dto.setId(showtime.getId().value());
        dto.setMovieTitle(showtime.getMovieTitle());
        dto.setRoom(showtime.getRoom());
        dto.setStartsAt(showtime.getStartsAt());
        dto.setEndsAt(showtime.getEndsAt());
        dto.setPosterUrl(showtime.getPosterUrl());
        dto.setBannerUrl(showtime.getBannerUrl());
        dto.setMovie(toMovie(showtime.getMovie()));
        dto.setPrice(showtime.getPrice().amount());
        dto.setTicketTypes(showtime.getTicketTypes().stream()
                .map(type -> new TicketTypeDto(type.getCode().value(), type.getLabel(), type.getPrice().amount()))
                .collect(Collectors.toList()));
        return dto;
    }
}
