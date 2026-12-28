import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface Stay {
  checkIn: string;
  checkOut: string;
  guests: number;
}

export interface Room {
  id: number;
  name: string;
  capacity: number;
  totalPrice: number;
}

export interface Booking {
  id: number;
  room: string;
  guestName: string;
  checkIn: string;
  checkOut: string;
  totalPrice: number;
  status: 'CONFIRMED' | 'CANCELLED';
}

/** Every call to the Java API goes through this service. */
@Injectable({ providedIn: 'root' })
export class BookingApi {
  private readonly http = inject(HttpClient);

  search(stay: Stay): Observable<Room[]> {
    return this.http.get<Room[]>('/api/rooms', { params: { ...stay } });
  }

  book(stay: Stay, room: Room, guestName: string, email: string): Observable<Booking> {
    // expectedPrice lets the server refuse if the price changed since the search
    const body = { ...stay, roomId: room.id, guestName, email, expectedPrice: room.totalPrice };
    return this.http.post<Booking>('/api/bookings', body);
  }

  cancel(id: number): Observable<Booking> {
    return this.http.post<Booking>(`/api/bookings/${id}/cancel`, null);
  }
}
