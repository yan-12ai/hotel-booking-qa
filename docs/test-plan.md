# Test plan

## What is tested

A small hotel booking app: search for a room, see a price, book it, cancel it.

| Rule | Detail |
|---|---|
| Weekend | Friday and Saturday nights cost 20% more |
| Quiet hotel | 10% off a night when under 40% of rooms are booked |
| Busy hotel | 25% more for a night when 80% or more are booked |
| Long stay | 10% off the total from 7 nights |
| Stay length | 1 to 30 nights, not in the past |
| Check-out day | The room is free for the next guest |
| Price shown | A guest is never charged a price they did not see |

## Where each thing is tested

| Level | Tool | Used for |
|---|---|---|
| Unit | JUnit 5 | Price and validation rules. Fast, so most boundary values go here |
| Angular page | Vitest | What the page does with each reply, using a pretend server |
| API | JUnit 5, Java HttpClient | Status codes, error messages, date overlaps |
| Database | JDBC, MySQL | Saved data, constraints, two people booking at once |
| UI | Selenium, Chrome | Only the main journeys, because these are the slowest tests |

## Highest risks

1. Two guests get the same room: TC-14, TC-23
2. A guest is charged the wrong price: TC-01 to TC-07, TC-19, TC-31
3. A cancelled room is never sold again: TC-15

## Done when

- Every high priority test passes
- No open bug of high severity
- `scripts/mutation-check.sh` reports nothing missed

## Not covered

Payments, logins, load testing, and browsers other than Chrome.
