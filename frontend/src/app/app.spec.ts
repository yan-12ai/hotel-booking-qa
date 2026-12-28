import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { App } from './app';

// The page on its own, with a pretend server
describe('Booking page', () => {
  let fixture: ComponentFixture<App>;
  let server: HttpTestingController;
  const page = () => fixture.nativeElement as HTMLElement;
  const submit = (button: string) => page().querySelector<HTMLButtonElement>(button)!.click();

  beforeEach(async () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    fixture = TestBed.createComponent(App);
    server = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  async function searchReturns(rooms: object[]) {
    submit('#searchBtn');
    server.expectOne((r) => r.url === '/api/rooms').flush(rooms);
    await fixture.whenStable();
  }

  it('TC-35 lists rooms with prices to 2 decimals', async () => {
    await searchReturns([{ id: 1, name: 'Standard 101', capacity: 2, totalPrice: 3600 }]);
    expect(page().querySelector('#rooms tr')!.textContent).toContain('₹3600.00');
  });

  it('TC-36 sends one request when Confirm is clicked twice, with the price shown', async () => {
    await searchReturns([{ id: 1, name: 'Standard 101', capacity: 2, totalPrice: 3600 }]);
    page().querySelector<HTMLButtonElement>('#rooms button')!.click();
    await fixture.whenStable();
    submit('#bookBtn');
    submit('#bookBtn');
    const request = server.expectOne('/api/bookings'); // fails if there are two
    expect(request.request.body.expectedPrice).toBe(3600);
  });

  it('TC-37 shows a message when the server cannot be reached', async () => {
    submit('#searchBtn');
    server.expectOne((r) => r.url === '/api/rooms').error(new ProgressEvent('error'));
    await fixture.whenStable();
    expect(page().querySelector('#error')!.textContent).toContain('Cannot reach the server');
  });
});
