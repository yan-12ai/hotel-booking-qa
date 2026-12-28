# Hotel Booking QA

Automated tests for a small hotel booking app, written in Java. The app lets you search for a room, see a price that changes with demand, then book or cancel.

![Search results](docs/img/search.png)

**34 test cases, 86 test runs**

| Level | Tools | Runs |
|---|---|---|
| Unit | JUnit 5 | 35 |
| API | JUnit 5, Java HttpClient | 35 |
| Database | JDBC, MySQL 8 | 8 |
| UI | Selenium, page object, headless Chrome | 8 |

- [Test plan](docs/test-plan.md): rules, risks and what is not covered
- [Test cases](docs/test-cases.csv): each ID matches the name of a test in the code
- [Bug reports](docs/bug-reports.md): 5 bugs found, 4 fixed, 1 open
- [SQL checks](db/checks.sql): queries for finding double bookings and wrong prices

## Run it

You need JDK 17 or newer, Maven, Chrome and Docker.

```bash
docker compose up -d
mvn test
```

The first start of MySQL takes about 30 seconds. **The tests empty the `hotel` database each time.**

Run one group: `mvn test "-Dgroups=unit"` (or `api`, `db`, `ui`). Unit tests do not need MySQL.

Without Docker, create a MySQL database and set `DB_URL`, `DB_USER` and `DB_PASSWORD`.

To open the app itself at http://localhost:8080:

```bash
mvn compile exec:java "-Dexec.args=--reset"
```

## API

| Request | What it does |
|---|---|
| `GET /api/rooms?checkIn=2027-02-01&checkOut=2027-02-03&guests=2` | Free rooms with prices |
| `POST /api/bookings` | Book a room |
| `GET /api/bookings/1` | Read a booking |
| `POST /api/bookings/1/cancel` | Cancel it |

## Do the tests notice when something breaks?

`scripts/mutation-check.sh` breaks one rule at a time, such as starting the busy price above 80% instead of at 80%, and runs the unit, API and database tests. All 12 changes are caught.

## Folders

```
src/main/java      the booking app
src/test/java      unit, api, db and ui tests
db/                schema, sample rooms, SQL checks
docs/              test plan, test cases, bug reports
```
