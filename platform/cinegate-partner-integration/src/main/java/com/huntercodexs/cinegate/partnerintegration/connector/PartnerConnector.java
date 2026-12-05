package com.huntercodexs.cinegate.partnerintegration.connector;

import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.domain.ConnectorType;
import com.huntercodexs.cinegate.partnerintegration.domain.Reservation;
import com.huntercodexs.cinegate.partnerintegration.domain.ReservationCode;
import com.huntercodexs.cinegate.partnerintegration.domain.IdempotencyKey;
import com.huntercodexs.cinegate.partnerintegration.domain.SeatSelection;
import com.huntercodexs.cinegate.partnerintegration.domain.Showtime;
import com.huntercodexs.cinegate.partnerintegration.domain.ShowtimeId;

import java.util.List;

/**
 * Talks to one kind of partner system and translates it to the platform contract (anti-corruption layer).
 * A new partner system = a new implementation; the sales services do not change.
 * Failures are reported as ApiException with CINEGATE-PARTNER-INTEGRATION error codes.
 */
public interface PartnerConnector {

    ConnectorType type();

    List<Showtime> showtimes(PartnerEntity partner);

    Showtime showtime(PartnerEntity partner, ShowtimeId showtimeId);

    /**
     * Reserves the seats. With an idempotency key (may be null), a repeated call returns the same reservation
     * instead of failing because the seats are already reserved.
     */
    Reservation reserve(PartnerEntity partner, ShowtimeId showtimeId, SeatSelection seats, IdempotencyKey key);

    Reservation confirm(PartnerEntity partner, ReservationCode code);

    Reservation release(PartnerEntity partner, ReservationCode code);
}
