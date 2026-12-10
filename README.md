# Rental tracker

A Java command-line application for tracking items you own, who has rented them, and when they are due back. Data is stored in SQLite and survives application restarts.

Developers: **Marlon Inno and Siim West**.

## Requirements

- For running locally: JDK 21 and Maven.
- For running in Docker: Docker installed and running (Docker Desktop on macOS). No local Java or Maven installation is needed.

No separate database server is needed. Maven downloads the dependencies, and the packaged JAR includes the SQLite JDBC driver.

## Build and run

Run commands from the project root:

```bash
mvn clean verify
java -jar rental-tracker.jar
```

`verify` compiles the application, runs tests, builds the executable JAR, and generates the JaCoCo coverage report. Use `mvn clean package` to build and test without generating the report.

If running the JAR reports `NoClassDefFoundError` or `ClassNotFoundException` for an application class, exit the application and run `mvn clean verify` again, then launch the rebuilt JAR from this project root. Packaging always recreates the application JAR before bundling dependencies so it does not reuse an older shaded JAR.

Item names are not unique: listing another item named `Ladder` creates a separate item with its own ID.

The default database is [data/rental-tracker.db](data/rental-tracker.db). It contains sample items and rental history.

Pass one argument to use another database:

```bash
java -jar rental-tracker.jar data/rental-tracker-clean.db
```

Choose a filename that does not already exist to demonstrate first launch. The parent directory must exist. The application creates the database and tables. Register or log in on every launch; the authenticated user owns the current inventory. Password entry requires an interactive terminal and is not echoed; redirected input and IDE consoles without Java console support cannot be used to enter passwords.

Relative database paths are resolved from the current working directory. Use the project root as the working directory when running `Main` in IntelliJ IDEA as well.

## Run with Docker

Run these commands from the project root. On macOS, start Docker Desktop first. Check that Docker is ready:

```bash
docker info
```

### Build and start

Build the image:

```bash
docker build -t rental-tracker .
```

The Dockerfile builds and tests the application with Maven, then copies the executable JAR into a Java 21 runtime image. The first build downloads the build images and Maven dependencies.

Start the interactive CLI:

```bash
docker run -it --name rental-tracker \
  --mount type=volume,source=rental-data,target=/app/data \
  rental-tracker
```

The `-it` options let you interact with the menu. The mount option automatically creates the named `rental-data` volume if it does not exist, or reuses it if it does. Running `docker volume create rental-data` beforehand is optional. The volume stores the database at `/app/data/rental-tracker.db` and logs at `/app/data/app.log`. The repository's seeded database is excluded from the image, so a fresh volume starts with an empty database and prompts for an owner username.

### Stop, restart, and check persistence

Choose **Exit** in the application to close the database and stop the container. Start the same container again with:

```bash
docker start -ai rental-tracker
```

To check persistence, list an item, exit, restart, and confirm that the item is still in your inventory.

To use a rebuilt image, exit the application first, remove the stopped container, and rebuild:

```bash
docker rm rental-tracker
docker build -t rental-tracker .
```

Then repeat the `docker run` command above with the same `rental-data` volume. Your account, items, rentals, and logs remain available because removing the container does not remove the named volume. Deleting the volume removes that saved data.

### View container logs

While the application is running, open another terminal and read its log file:

```bash
docker exec rental-tracker cat /app/data/app.log
```

To follow new entries as they are written:

```bash
docker exec rental-tracker tail -f /app/data/app.log
```

Press Ctrl+C in that terminal to stop following the log; the application keeps running.

You can also copy the log from a running or stopped container to your current directory:

```bash
docker cp rental-tracker:/app/data/app.log ./container-app.log
```

## Using the application

Enter an option number and press Enter:

```text
=== Rental tracker ===
1) List an item
2) View my inventory
3) Record a rental
4) Confirm a return
5) Exit
```

| Option | Behavior |
| --- | --- |
| List an item | Enter a name, description, and positive cost per day. The item becomes available. |
| View my inventory | Browse all owned items, including rented and unlisted items. Open an item to view details and delist or relist it. |
| Record a rental | Select one of your available items, enter an already registered renter's username and a positive number of days. |
| Confirm a return | Browse active rentals in due-date order. Open a rental and confirm its return. |
| Exit | Leave the menu loop and close the database connection. |

Lists show up to five items per page. Next and Previous appear only when those pages exist. Lists have a Back to menu option; detail screens have Back to list. Pagination adjusts when an item leaves a list.

Item details show the name, description, cost per day, status, owner, and listing timestamp. Rental details show the item name, renter, start time, end time, and rental status.

### Item and rental states

| Current item status | Action | Result |
| --- | --- | --- |
| `available` | Record rental | `rented` |
| `available` | Delist | `unlisted` |
| `rented` | Confirm return | `available` |
| `rented` | Delist | `unlisted`; the rental remains active |
| `unlisted` | Confirm its active rental's return | Remains `unlisted` |
| `unlisted` | Relist | `available`, only if no active rental exists |

The domain state machine rejects other transitions. Service checks prevent renting unavailable items and relisting items that are still out. Rental end time is start time plus the requested number of days. Returning an item changes its rental from `active` to `closed` and records `returned_at`; rental history is retained.

## Architecture

`Main` opens the database, constructs repositories and services, and starts the console UI.

| Layer | Package | Responsibility |
| --- | --- | --- |
| Transport | `transport`, `transport.pages` | Input, menus, pagination, detail views, and error display. Calls services. |
| Service | `service` | Ownership checks, renter reuse, duration calculations, and business rules. Calls repositories and domain methods. |
| Repository | `repository` | Queries, inserts, status updates, row mapping, SQL exception translation, schema initialization, and rental transactions. |
| Domain | `domain` | Entities, field validators, and status enums, including the item state machine. |
| Infrastructure | `infrastructure` | Manages SQLite connections, delegates schema initialization to the repository layer, and writes structured logs. |

`util.VerifyMapping` validates JDBC values before repositories construct domain objects. Transport and service classes do not execute SQL. `repository.SchemaInitializer` creates the tables and enables foreign-key enforcement on each application connection. All SQL statements live in the repository layer; infrastructure manages the connection lifecycle.

`UserService.register` and `login` validate credentials with `UserValidator` and use the infrastructure password hasher. Registration stores a bcrypt hash; the CLI then signs the user in. Login rejects missing or invalid hashes. The current rental flow records rentals of the signed-in user's items to an existing registered user; browsing and renting other users' listings is not yet implemented.

Passwords must be at most 72 UTF-8 bytes, bcrypt's input limit; multibyte characters count as multiple bytes. Existing passwords exceeding this limit must be reset before they can be used; the application does not yet provide a reset flow for accounts that already have a hash.

Rental insertion and its item-status update share a transaction. Closing a rental and updating its item status also share a transaction. Repository failures are propagated rather than treated as successful operations.

### Error handling

- Opening failures become `DatabaseConnectionException`.
- `SqlExceptionTranslator` converts repository SQL failures into typed exceptions, including distinct UNIQUE, NOT NULL, CHECK, and foreign-key exceptions.
- Invalid row values produce `MappingException`. Optional searches return an empty result; required lookups report a not-found or business exception.
- `InvalidInputException` identifies invalid fields. `ValidatedInput` displays the message, logs the rejection, and retries that field. Services also validate before repository access.
- Recoverable action failures display a readable message and return control to the current screen or main menu. Startup and fatal failures exit with a nonzero status.
- Failed initialization triggers connection cleanup. A cleanup failure is attached as a suppressed exception, preserving the original initialization error.

### Logging

The application appends structured entries to `data/app.log`, creating missing parent directories. Log files are generated at runtime and should not be committed to Git. Entries contain a UTC timestamp, severity, event, and context fields. Successful actions and connection lifecycle events use `INFO`; validation and business rejections use `WARN`; database and unexpected failures use `ERROR`.

Field validation rules live in `ItemValidator`, `RentalValidator`, and `UserValidator`. Forms reuse these rules for field retries, while services enforce them again before saving. Validator failure logs identify the entity and a field/reason code without recording raw input. `ConsoleInput` logs invalid numeric input and rejected menu selections at `WARN` level with the `validation.failed` event and `field` and `error` context, displays a readable message, and retries. Parsing failures and out-of-range menu choices use distinct error codes. Successful rental logs include the relevant item, rental, and user IDs.

Pages log handled failures once; `MainMenu` displays propagated failures without logging them again. `Main` handles fatal startup, shutdown, and unexpected failures. If logging a successful save fails, the operation still reports success and a warning is written to standard error: the database change has already been saved and should not be retried. Other logging failures still cause the application to exit with a short standard-error message rather than repeatedly calling the failing logger. Exception-context formatting includes exception types, a stack location, and directly suppressed exceptions; it does not copy exception messages into logs.

Override the log destination with the `rental.log.path` Java system property, for example:

```bash
java -Drental.log.path=data/demo.log -jar rental-tracker.jar
```

A filename without a directory, such as `-Drental.log.path=app.log`, writes the log in the current working directory.

Passwords and password hashes must never be passed to the logger. Authentication is not implemented in this single-owner version; the logging tests verify that exception messages containing credential markers are omitted by the exception-context formatter.

## Database ER diagram

This diagram describes the schema created by [SchemaInitializer.java](src/main/java/repository/SchemaInitializer.java). `PK`, `FK`, and `UK` mean primary key, foreign key, and unique key. Each item has one owner; each rental references one item and one renter. Users and items can exist without rentals.

```mermaid
erDiagram
    users ||--o{ listed_items : owns
    users ||--o{ rentals : rents
    listed_items ||--o{ rentals : has_history

    users {
        INTEGER id PK "AUTOINCREMENT"
        TEXT username UK "NOT NULL"
        TEXT password "nullable; DEFAULT NULL"
        TEXT created_at "NOT NULL; DEFAULT CURRENT_TIMESTAMP"
    }

    listed_items {
        INTEGER item_id PK
        INTEGER owner_id FK "NOT NULL; references users.id"
        TEXT item_name "NOT NULL"
        TEXT description "NOT NULL"
        REAL cost_per_day "NOT NULL; CHECK greater than 0"
        TEXT status "NOT NULL; CHECK available, rented, unlisted"
        TEXT created_at "nullable; DEFAULT CURRENT_TIMESTAMP"
    }

    rentals {
        INTEGER rental_id PK
        INTEGER item_id FK "NOT NULL; references listed_items.item_id"
        INTEGER renter_id FK "NOT NULL; references users.id"
        TEXT start_time "nullable; DEFAULT CURRENT_TIMESTAMP"
        TEXT end_time "NOT NULL"
        TEXT returned_at "nullable; DEFAULT NULL"
        TEXT status "NOT NULL; CHECK active, closed"
    }
```

Foreign-key enforcement is enabled on every connection opened by `SQLite`. The CHECK constraints are:

```sql
-- listed_items
CHECK (cost_per_day > 0)
CHECK (status IN ('available', 'rented', 'unlisted'))

-- rentals
CHECK (status IN ('active', 'closed'))
```

Foreign keys use SQLite's default `NO ACTION` behavior; no cascading deletes are configured. Items are delisted through status changes rather than deleted. Integer primary keys are generated when omitted; only `users.id` explicitly uses `AUTOINCREMENT`.

`CURRENT_TIMESTAMP` supplies database defaults. The rental service explicitly supplies start and end times in `yyyy-MM-dd HH:mm` format using its clock. Timestamps are stored as text.

The optional [sample-data.sql](data/sample-data.sql) contains item and rental fixtures and is not loaded automatically. To initialize a separate fresh sample database, build the JAR, then run:

```bash
java -cp rental-tracker.jar SeedSampleUsers data/sample.db
sqlite3 data/sample.db < data/sample-data.sql
```

The seed utility requires an interactive terminal and prompts privately for a password for each sample account. It hashes each password before storage; no credentials are supplied in arguments or stored in the SQL script. The SQL fixtures require a fresh database where the four sample users have IDs 1–4; do not load them into an existing database.

To reset passwordless legacy accounts without deleting their items or rentals, run the same seed command with the existing database path. It prompts for each passwordless account and missing sample account; accounts that already have passwords are unchanged. The reset is transactional.

## Tests and coverage

```bash
# Run all tests
mvn test

# Run tests, build the JAR, and regenerate coverage
mvn clean verify
```

Open `target/site/jacoco/index.html` locally for the latest generated report. A snapshot is included at [docs/coverage/jacoco/index.html](docs/coverage/jacoco/index.html); open it locally if your Git host displays its HTML source.

Tests cover repository operations and constraints, service rules and state transitions, mapping failures, console navigation and EOF, startup, and transaction rollback. They use temporary SQLite files and repository-created ordinary fixtures. Persisted results are checked with direct SQL where applicable. Deliberately malformed tables and triggers exercise failure paths.

Failure-injection tests use JDBC proxy wrappers around real SQLite connections to simulate lookup, close, and auto-commit restoration failures. Some transport tests also override services to exercise defensive exception handling that form validation normally prevents. These are test doubles; core persistence and business-rule tests use real SQLite. This distinction should be disclosed when reviewing the project's “never a mock” requirement.

Logging tests check formatting, appending, filename-only paths, directory/file failures, exception context, and omission of credential markers from exception messages. Input tests also verify the log level, event, field, error code, and exactly one entry per rejection. A regression test verifies that a log-write failure after saving still reports success and leaves exactly one item in SQLite. Tests that override `rental.log.path` use temporary destinations and restore the property afterward; the filename-only test uses a unique filename in the working directory and deletes it in a `finally` block. Other tests may still append to the default log. Tests changing system streams or properties should run sequentially.

The latest verified suite contains **183 passing tests**, with no failures, errors, or skipped tests. The refreshed JaCoCo snapshot shows **100% instruction, line, branch, method, class, and complexity coverage**. Coverage confirms execution, not completeness of assertions.

`TerminalIntegrationTest` launches the application and account seeder in a real pseudo-terminal, using the `script` utility on macOS or Linux. This tests Java console input and verifies that passwords are not echoed. Ensure `script` is available on the test runner (on Linux it is typically supplied by util-linux). These tests use temporary databases and append their child-JVM JaCoCo data to the test run's report. The remaining tests use normal JUnit input and temporary SQLite databases. Run tests sequentially because some replace system streams and properties.

After changing code or tests, run `mvn clean verify` and refresh the committed snapshot:

```bash
mkdir -p docs/coverage/jacoco
cp -R target/site/jacoco/. docs/coverage/jacoco/
```
