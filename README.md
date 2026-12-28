# Hotel Booking QA

Automated tests for a small hotel booking app with a Java API and an Angular page. The app lets you search for a room, see a price that changes with demand, then book or cancel.

![Search results](docs/img/search.png)

**37 test cases, 89 test runs**

| Level | Tools | Runs |
|---|---|---|
| Unit | JUnit 5 | 35 |
| Angular page | Vitest, pretend server | 3 |
| API | JUnit 5, Java HttpClient | 35 |
| Database | JDBC, MySQL 8 | 8 |
| UI | Selenium, page object, headless Chrome | 8 |

- [Test plan](docs/test-plan.md): rules, risks and what is not covered
- [Test cases](docs/test-cases.csv): each ID matches the name of a test in the code
- [Bug reports](docs/bug-reports.md): 5 bugs found, 4 fixed, 1 open
- [SQL checks](db/checks.sql): queries for finding double bookings and wrong prices

## Run it

You need JDK 17 or newer, Maven, Node.js 24, Chrome and Docker.

```bash
docker compose up -d

cd frontend
npm ci
npm test -- --watch=false
npm run build
cd ..

mvn test
```

The UI tests use the built page, so run `npm run build` again after changing anything in `frontend`.

The first start of MySQL takes about 30 seconds. **The tests empty the `hotel` database each time.**

Run one group: `mvn test "-Dgroups=unit"` (or `api`, `db`, `ui`). Unit tests do not need MySQL.

Without Docker, create a MySQL database and set `DB_URL`, `DB_USER` and `DB_PASSWORD`.

To open the app itself at http://localhost:8080:

```bash
mvn compile exec:java "-Dexec.args=--reset"
```

While working on the page, keep that running and use `npm start` in `frontend`. It opens http://localhost:4200 and reloads when you save.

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
src/main/java      the booking API
frontend/          the Angular page and its tests
src/test/java      unit, api, db and ui tests
db/                schema, sample rooms, SQL checks
docs/              test plan, test cases, bug reports
```
