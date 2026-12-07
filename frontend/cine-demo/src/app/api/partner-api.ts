import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  BackOfficeCharge, BackOfficeReservation, Charge, ChargeStatus, DemoSettings, EventDelivery, Fault, FaultOperation,
  MovieDetails, NewEvent, NewShowtime, PartnerEvent, Showtime, ShowtimeDetail, ShowtimeMedia,
} from '../models';

/**
 * Back-office and demo controls of the simulator (X-Api-Key and X-Back-Office added by the apiKeyInterceptor).
 */
@Injectable({ providedIn: 'root' })
export class PartnerApi {
  private readonly http = inject(HttpClient);
  private readonly api = `${environment.simulatorBaseUrl}/api`;

  showtimes(): Observable<Showtime[]> {
    return this.http.get<Showtime[]>(`${this.api}/showtimes`);
  }

  showtime(id: number): Observable<ShowtimeDetail> {
    return this.http.get<ShowtimeDetail>(`${this.api}/showtimes/${id}`);
  }

  createShowtime(showtime: NewShowtime): Observable<ShowtimeDetail> {
    return this.http.post<ShowtimeDetail>(`${this.api}/demo/showtimes`, showtime);
  }

  /** Poster and banner of a showtime (spec 036). */
  updateMedia(id: number, media: ShowtimeMedia): Observable<ShowtimeDetail> {
    return this.http.put<ShowtimeDetail>(`${this.api}/demo/showtimes/${id}/media`, media);
  }

  /** Movie sheet of a showtime (spec 036, R14); every field null removes it. */
  updateMovie(id: number, movie: MovieDetails): Observable<ShowtimeDetail> {
    return this.http.put<ShowtimeDetail>(`${this.api}/demo/showtimes/${id}/movie`, movie);
  }

  cancelShowtime(id: number): Observable<Showtime> {
    return this.http.post<Showtime>(`${this.api}/showtimes/${id}/cancel`, null);
  }

  sellAtBoxOffice(id: number, seats: string[]): Observable<ShowtimeDetail> {
    return this.http.post<ShowtimeDetail>(`${this.api}/showtimes/${id}/box-office-sales`, { seats });
  }

  releaseAtBoxOffice(reservationCode: string): Observable<unknown> {
    return this.http.post(`${this.api}/reservations/${encodeURIComponent(reservationCode)}/box-office-release`, null);
  }

  reservations(showtimeId?: number, limit = 50): Observable<BackOfficeReservation[]> {
    const params: Record<string, string> = { limit: String(limit) };
    if (showtimeId != null) {
      params['showtimeId'] = String(showtimeId);
    }
    return this.http.get<BackOfficeReservation[]>(`${this.api}/demo/reservations`, { params });
  }

  charges(status?: ChargeStatus, limit = 50): Observable<BackOfficeCharge[]> {
    const params: Record<string, string> = { limit: String(limit) };
    if (status) {
      params['status'] = status;
    }
    return this.http.get<BackOfficeCharge[]>(`${this.api}/demo/charges`, { params });
  }

  payCharge(chargeId: string, approved: boolean, issueInvoice = true, late = false): Observable<Charge> {
    return this.http.post<Charge>(`${this.api}/demo/charges/${encodeURIComponent(chargeId)}/pay`,
      { outcome: approved ? 'APPROVED' : 'REFUSED', issueInvoice, late });
  }

  issueInvoice(chargeId: string): Observable<Charge> {
    return this.http.post<Charge>(`${this.api}/demo/charges/${encodeURIComponent(chargeId)}/invoice`, null);
  }

  events(): Observable<PartnerEvent[]> {
    return this.http.get<PartnerEvent[]>(`${this.api}/demo/events`);
  }

  replayEvent(eventId: string): Observable<EventDelivery> {
    return this.http.post<EventDelivery>(`${this.api}/demo/events/${encodeURIComponent(eventId)}/replay`, null);
  }

  sendEvent(event: NewEvent): Observable<EventDelivery> {
    return this.http.post<EventDelivery>(`${this.api}/demo/events`, event);
  }

  faults(): Observable<Fault[]> {
    return this.http.get<Fault[]>(`${this.api}/demo/faults`);
  }

  putFault(fault: Fault): Observable<Fault[]> {
    return this.http.put<Fault[]>(`${this.api}/demo/faults`, fault);
  }

  clearFault(operation: FaultOperation): Observable<unknown> {
    return this.http.delete(`${this.api}/demo/faults/${operation}`);
  }

  clearFaults(): Observable<unknown> {
    return this.http.delete(`${this.api}/demo/faults`);
  }

  settings(): Observable<DemoSettings> {
    return this.http.get<DemoSettings>(`${this.api}/demo/settings`);
  }

  saveSettings(holdSeconds: number | null): Observable<DemoSettings> {
    return this.http.put<DemoSettings>(`${this.api}/demo/settings`, { holdSeconds });
  }

  expireNow(): Observable<{ expired: number }> {
    return this.http.post<{ expired: number }>(`${this.api}/demo/expirations`, null);
  }
}
