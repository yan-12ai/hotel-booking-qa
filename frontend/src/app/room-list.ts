import { Component, input, output } from '@angular/core';
import { Room } from './booking-api';

/** Shows the rooms it is given and tells the parent which one was chosen. */
@Component({
  selector: 'app-room-list',
  template: `
    @if (rooms().length > 0) {
      <table>
        <thead>
          <tr><th>Room</th><th>Sleeps</th><th>Total</th><th></th></tr>
        </thead>
        <tbody id="rooms">
          @for (room of rooms(); track room.id) {
            <tr>
              <td>{{ room.name }}</td>
              <td>{{ room.capacity }}</td>
              <td>₹{{ room.totalPrice.toFixed(2) }}</td>
              <td><button type="button" (click)="chosen.emit(room)">Book</button></td>
            </tr>
          }
        </tbody>
      </table>
    } @else {
      <p id="none">No rooms available for these dates.</p>
    }
  `,
})
export class RoomList {
  readonly rooms = input.required<Room[]>();
  readonly chosen = output<Room>();
}
