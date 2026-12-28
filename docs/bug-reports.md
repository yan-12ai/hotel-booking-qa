# Bug reports

BUG-01 to BUG-05 came from exploratory testing after the first 30 test cases were passing. The fixed ones each have a regression test that fails on the old code.

| ID | Summary | Severity | Priority | Status | Test |
|---|---|---|---|---|---|
| BUG-01 | Guest is charged more than the price shown | High | High | Fixed | TC-31 |
| BUG-02 | Double clicking Confirm shows an error on a successful booking | Medium | High | Fixed | TC-32 |
| BUG-03 | Searching a year above 9999 returns a 500 error | Low | Low | Fixed | TC-33 |
| BUG-04 | The last guest's name and email stay in the form | Medium | Medium | Fixed | TC-34 |
| BUG-05 | Text after the JSON body is ignored | Low | Low | Open | none yet |

## BUG-01 Guest is charged more than the price shown

**Steps**
1. Search 5 to 6 April 2027 for 2 guests in an empty hotel. Suite 401 shows ₹7200.00.
2. Before confirming, book rooms 1 to 4 for the same night from another session.
3. Confirm the Suite 401 booking.

**Expected:** the guest pays ₹7200.00, or is told the price has changed.
**Actual:** the booking is made at ₹8000.00 with no warning.
**Cause:** the price is worked out again when booking, and the hotel had moved from 0% to 40% full.
**Fix:** the page sends the price it showed. If it no longer matches, the API returns 409 with the new price.

## BUG-02 Double clicking Confirm shows an error on a successful booking

**Steps**
1. Search, choose a room and fill in a valid name and email.
2. Double click Confirm booking.

**Expected:** one booking and no error.
**Actual:** the booking is confirmed, but "Room is already booked for these dates" is shown above it.
**Cause:** two requests are sent. The first succeeds and the second is refused.
**Fix:** the button is disabled until the server replies.

## BUG-03 Searching a year above 9999 returns a 500 error

**Steps**
1. Send `GET /api/rooms?checkIn=%2B12000-01-01&checkOut=%2B12000-01-02&guests=1`

**Expected:** 400 with a message about the date.
**Actual:** 500 "Something went wrong". The log shows `Incorrect DATE value: '12000-01-01'`.
**Cause:** Java accepts years above 9999 and MySQL does not.
**Fix:** only dates written as `YYYY-MM-DD` are accepted.

## BUG-04 The last guest's name and email stay in the form

**Steps**
1. Make a booking.
2. Search again and choose another room.

**Expected:** the name and email boxes are empty.
**Actual:** they still hold the last guest's details, which matters on a shared computer.
**Fix:** the form is cleared after a booking.

## BUG-05 Text after the JSON body is ignored

**Steps**
1. Send a valid booking to `POST /api/bookings` with the word `garbage` after the closing brace.

**Expected:** 400 "Body is not valid JSON".
**Actual:** 201, and the booking is made.
**Why it is open:** the booking itself is correct, so the risk is low.
