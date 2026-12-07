package com.huntercodexs.cinegate.partnersimulator.mapper;

import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeMethod;
import com.huntercodexs.cinegate.partnersimulator.domain.MovieDetails;
import com.huntercodexs.cinegate.partnersimulator.dto.ChargeDto;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.dto.*;
import com.huntercodexs.cinegate.partnersimulator.dto.backoffice.BackOfficeChargeDto;
import com.huntercodexs.cinegate.partnersimulator.dto.backoffice.BackOfficeReservationDto;
import com.huntercodexs.cinegate.partnersimulator.dto.checkout.CheckoutChargeDto;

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
        return fillCharge(new ChargeDto(), entity, checkoutBaseUrl);
    }

    /** Back-office view of a charge (spec 034): the charge plus the showtime and the seats it pays. */
    public static BackOfficeChargeDto toBackOfficeCharge(ChargeEntity entity, String checkoutBaseUrl) {
        BackOfficeChargeDto dto = fillCharge(new BackOfficeChargeDto(), entity, checkoutBaseUrl);
        ReservationEntity reservation = entity.getReservation();
        dto.setShowtimeId(reservation.getShowtime().getId());
        dto.setMovieTitle(reservation.getShowtime().getMovieTitle());
        dto.setSeats(reservation.getSeats().values());
        dto.setCreatedAt(entity.getCreatedAt());
        return dto;
    }

    /** Back-office view of a reservation (spec 034), with its charge (null when not charged). */
    public static BackOfficeReservationDto toBackOfficeReservation(ReservationEntity entity, ChargeEntity charge,
                                                                   String checkoutBaseUrl) {
        BackOfficeReservationDto dto = new BackOfficeReservationDto();
        dto.setCode(entity.getCode().value());
        dto.setShowtimeId(entity.getShowtime().getId());
        dto.setMovieTitle(entity.getShowtime().getMovieTitle());
        dto.setSeats(entity.getSeats().values());
        dto.setStatus(entity.getStatus().name());
        dto.setExpiresAt(entity.getExpiresAt());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setCharge(charge == null ? null : toCharge(charge, checkoutBaseUrl));
        return dto;
    }

    /** What the customer sees in the partner checkout (spec 034): no reservation code, no transaction. */
    public static CheckoutChargeDto toCheckout(ChargeEntity entity, String partnerName) {
        ReservationEntity reservation = entity.getReservation();
        ShowtimeEntity showtime = reservation.getShowtime();
        CheckoutChargeDto dto = new CheckoutChargeDto();
        dto.setChargeId(entity.getChargeId());
        dto.setPartnerName(partnerName);
        dto.setMethod(entity.getMethod().name());
        dto.setStatus(entity.getStatus().name());
        dto.setAmount(entity.getAmount().amount());
        dto.setExpiresAt(entity.getExpiresAt());
        dto.setPaidAt(entity.getPaidAt());
        dto.setInvoiceNumber(entity.getInvoiceCanceledAt() == null ? entity.getInvoiceNumber() : null);
        dto.setMovieTitle(showtime.getMovieTitle());
        dto.setRoom(showtime.getRoom());
        dto.setStartsAt(showtime.getStartsAt());
        dto.setSeats(reservation.getSeats().values());
        return dto;
    }

    /*the card checkout page of the partner (spec 034): <base>/<chargeId>*/
    public static String checkoutUrl(String checkoutBaseUrl, String chargeId) {
        return checkoutBaseUrl + "/" + chargeId;
    }

    /*simulated PIX "copia e cola" of the partner (not a real EMV payload)*/
    public static String pixPayload(ChargeEntity entity) {
        return "PIX-PARTNER-SIM|" + entity.getChargeId() + "|" + entity.getAmount().amount().toPlainString();
    }

    /** Charge id inside a simulated PIX code, or null when the code is not one. */
    public static String chargeIdOfPix(String pixCode) {
        String[] parts = pixCode == null ? new String[0] : pixCode.trim().split("\\|");
        return parts.length == 3 && "PIX-PARTNER-SIM".equals(parts[0]) && !parts[1].isEmpty() ? parts[1] : null;
    }

    private static <T extends ChargeDto> T fillCharge(T dto, ChargeEntity entity, String checkoutBaseUrl) {
        dto.setChargeId(entity.getChargeId());
        dto.setReservationCode(entity.getReservation().getCode().value());
        dto.setMethod(entity.getMethod().name());
        dto.setAmount(entity.getAmount().amount());
        dto.setStatus(entity.getStatus().name());
        if (entity.getMethod() == ChargeMethod.CREDIT_CARD) {
            dto.setCheckoutUrl(checkoutUrl(checkoutBaseUrl, entity.getChargeId()));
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

    /** Spec 036, R14: the movie sheet (null = none). */
    public static MovieDetailsDto toMovie(MovieDetails movie) {
        if (movie == null) {
            return null;
        }
        MovieDetailsDto dto = new MovieDetailsDto();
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

    /** Spec 036, R14: the sheet sent in a request; invalid = IllegalArgumentException. */
    public static MovieDetails toMovieDetails(MovieDetailsDto dto) {
        if (dto == null) {
            return null;
        }
        return MovieDetails.builder()
                .originalTitle(dto.getOriginalTitle())
                .synopsis(dto.getSynopsis())
                .ageRating(dto.getAgeRating())
                .contentDescriptors(dto.getContentDescriptors())
                .genres(dto.getGenres())
                .director(dto.getDirector())
                .cast(dto.getCast())
                .country(dto.getCountry())
                .releaseYear(dto.getReleaseYear())
                .distributor(dto.getDistributor())
                .trailerUrl(dto.getTrailerUrl())
                .build();
    }

    private static <T extends ShowtimeDto> T fill(T dto, ShowtimeEntity entity) {
        dto.setId(entity.getId());
        dto.setMovieTitle(entity.getMovieTitle());
        dto.setRoom(entity.getRoom());
        dto.setStartsAt(entity.getStartsAt());
        dto.setEndsAt(entity.getEndsAt());
        dto.setPrice(entity.getPrice().amount());
        dto.setStatus(entity.getStatus().name());
        dto.setPosterUrl(entity.getPosterUrl());
        dto.setBannerUrl(entity.getBannerUrl());
        dto.setMovie(toMovie(entity.getMovie()));
        dto.setTicketTypes(entity.getTicketTypes().stream()
                .map(type -> new TicketTypeDto(type.getCode().value(), type.getLabel(), type.getPrice().amount()))
                .collect(Collectors.toList()));
        return dto;
    }
}
