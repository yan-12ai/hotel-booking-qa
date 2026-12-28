import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable, finalize } from 'rxjs';
import { Booking, BookingApi, Room, Stay } from './booking-api';
import { RoomList } from './room-list';

@Component({
  selector: 'app-root',
  imports: [FormsModule, RoomList],
  templateUrl: './app.html',
})
export class App {
  private readonly api = inject(BookingApi);
  private stay!: Stay; // the search that the rooms on screen belong to

  // Form fields
  protected readonly checkIn = signal('');
  protected readonly checkOut = signal('');
  protected readonly guests = signal(2);
  protected readonly name = signal('');
  protected readonly email = signal('');

  // What the page shows. null means "hide this part".
  protected readonly rooms = signal<Room[] | null>(null);
  protected readonly room = signal<Room | null>(null);
  protected readonly booking = signal<Booking | null>(null);
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected search(): void {
    this.rooms.set(null);
    this.room.set(null);
    this.booking.set(null);
    const stay = { checkIn: this.checkIn(), checkOut: this.checkOut(), guests: this.guests() };
    this.send(this.api.search(stay), (rooms) => {
      this.stay = stay;
      this.rooms.set(rooms);
    });
  }

  protected book(): void {
    this.send(this.api.book(this.stay, this.room()!, this.name(), this.email()), (booking) => {
      this.booking.set(booking);
      this.rooms.set(null);
      this.room.set(null);
      this.name.set('');
      this.email.set('');
    });
  }

  protected cancel(): void {
    this.send(this.api.cancel(this.booking()!.id), (booking) => this.booking.set(booking));
  }

  /** Sends one request at a time, so a double click cannot book twice. */
  private send<T>(request: Observable<T>, onSuccess: (result: T) => void): void {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    request.pipe(finalize(() => this.busy.set(false))).subscribe({
      next: onSuccess,
      error: (e: HttpErrorResponse) =>
        this.error.set(e.error?.error ?? 'Cannot reach the server. Please try again'),
    });
  }
}
