# Rental tracker

A multi-user Java command-line application for listing items, renting other users’ items, and confirming returns as the owner. Each user signs in to their own account. Data is stored in SQLite and survives application restarts.

Developers: **Marlon Inno and Siim West**.

## Requirements

- For building and testing locally: JDK 21, Maven, and the `script` utility on macOS or Linux for terminal integration tests.
- For running the packaged JAR: Java 21. Interactive login and registration also require a terminal.
- For [CSV export and the merge demo](#merge-two-populated-databases), install the SQLite command-line shell (`sqlite3`).
- For running in Docker: Docker with Compose installed and running (Docker Desktop on macOS). No local Java or Maven installation is needed.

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

The default database is [data/rental-tracker.db](data/rental-tracker.db). The included sample database contains four accounts, eight items and five rentals (two active and three closed).

| Sample username | Password |
| --- | --- |
| liisa | password |
| meelis | password |
| marili | password |
| siim | password |

These are demonstration accounts. Their passwords are stored as bcrypt hashes in the database.

Pass one argument to use another database:

```bash
java -jar rental-tracker.jar data/rental-tracker-clean.db
```

Choose a filename that does not already exist to demonstrate first launch. The parent directory must exist. The application creates the database and tables. Register or log in on every launch; the authenticated user owns the current inventory. Password entry requires an interactive terminal and is not echoed; redirected input and IDE consoles without Java console support cannot be used to enter passwords.

Relative database paths are resolved from the current working directory. Use the project root as the working directory when running `Main` in IntelliJ IDEA as well.

## Run with Docker Compose

From a fresh clone, open the project root and start Docker (Docker Desktop on macOS). Start the interactive application with:

```bash
docker compose run --rm app
```

[compose.yaml](compose.yaml) defines the `app` service, builds from the existing [Dockerfile](Dockerfile), and enables interactive input. On first use, Compose builds the image if it is missing. The Dockerfile runs Maven to compile, test, and package the application, then copies the JAR into a Java 21 runtime image. No local Java or Maven installation is needed.

The repository's seeded database is excluded from the image. A fresh volume starts with an empty database and shows **Log in / Register**. Choose **Register** to create the first account. The sample accounts listed above are available in the included local database, not automatically in a new Docker volume.

### Configuration and storage

Compose supplies these environment variables and creates the named volumes automatically:

| Environment variable | Container path | Named volume | Contents |
| --- | --- | --- | --- |
| `DATABASE_PATH` | `/app/data/rental-tracker.db` | `rental-data`, mounted at `/app/data` | SQLite database |
| `LOG_PATH` | `/app/logs/app.log` | `rental-logs`, mounted at `/app/logs` | Application logs |

SQLite is embedded; no separate database service is needed. Compose normally prefixes volume names with the project name. Use the same Compose project name when restarting to reuse the same data. These are separate volumes from any earlier manually created `rental-data` volume used with `docker run`; existing data is not migrated automatically.

For local runs, path selection follows this order:

- Database: command-line argument, then `DATABASE_PATH`, then `data/rental-tracker.db`.
- Log: Java system property `rental.log.path`, then `LOG_PATH`, then `data/app.log`.

Missing or blank environment variables fall back to defaults. A missing or blank log system property falls back to `LOG_PATH`. Relative paths are resolved from the working directory. The database parent directory must exist; the logger creates missing log directories.

### Restart, rebuild, and check persistence

Choose **Exit** to close the application. `--rm` removes the container after it exits, but retains the named volumes. Start another session with the same command:

```bash
docker compose run --rm app
```

After changing the code or Dockerfile, rebuild before starting:

```bash
docker compose build
docker compose run --rm app
```

To demonstrate persistence, register an account, list an item, and exit. Then run:

```bash
docker compose down
docker compose build
docker compose run --rm app
```

Log in with the same account and confirm that the item remains in your inventory. Both named volumes survive `docker compose down` and image rebuilds. Adding `--volumes` to `down` deletes the saved database and logs.

### View logs

Read the log from its volume, including after the application has exited:

```bash
docker compose run --rm --entrypoint cat app /app/logs/app.log
```

To follow new entries in another terminal:

```bash
docker compose run --rm --entrypoint tail app -f /app/logs/app.log
```

Press Ctrl+C to stop following the log. This stops the log-viewing container; the application in the other terminal keeps running. The log file is created when the application first writes a log entry.

## Using the application

Each launch starts with **Log in** or **Register**. Both ask for a username and password. Registration signs you in immediately. A taken username or incorrect credentials produces a readable message and returns to the authentication prompt.

After authentication, enter an option number and press Enter:

```text
=== Rental tracker ===
1) List an item
2) View my inventory
3) Browse listings
4) Confirm a return
5) Exit
```

| Option | Behavior |
| --- | --- |
| List an item | Enter a name, description, and a finite cost per day greater than or equal to zero. The item becomes available and belongs to the signed-in user. |
| View my inventory | Browse all owned items, including rented and unlisted items. Open an item to view details and delist or relist it. |
| Browse listings | View available items owned by other users, with cost per day and owner username. Select an item and enter at least one rental day. The signed-in user becomes the renter automatically. |
| Confirm a return | Browse active rentals of your own items in due-date order. Open a rental and confirm its return as the owner. |
| Exit | Log out, close the database connection, and end the application. The next launch asks you to authenticate again. |

Lists show up to five items per page. Next and Previous appear only when those pages exist. Lists have a Back to menu option; detail screens have Back to list. Pagination adjusts when an item leaves a list.

Item details show the name, description, cost per day, status, owner, and listing timestamp. Rental details show the item name, renter, start time, end time, and rental status.

### Item and rental states

| Current item status | Action | Result |
| --- | --- | --- |
| `available` | Rent | `rented` |
| `available` | Delist | `unlisted` |
| `rented` | Confirm return | `available` |
| `rented` | Delist | `unlisted`; the rental remains active |
| `unlisted` | Confirm its active rental's return | Remains `unlisted` |
| `unlisted` | Relist | `available`, only if no active rental exists |

The domain state machine rejects other transitions. Service checks prevent renting your own or unavailable items and relisting items that are still out. Only an item’s owner can delist, relist, or confirm its return; the services enforce these checks independently of the menu. Rental end time is start time plus the requested number of days. Returning an item changes its rental from `active` to `closed` and records `returned_at`; rental history is retained.

## Architecture

`Main` opens the database, constructs repositories and services, and runs either the interactive menu or the import command.

| Layer | Package | Responsibility |
| --- | --- | --- |
| Transport | `transport`, `transport.pages` | Input, menus, pagination, detail views, and error display. Calls services. |
| Service | `service` | Authentication, session identity, ownership checks, duration calculations, and business rules. Calls repositories and domain methods. |
| Repository | `repository` | Queries, inserts, status updates, row mapping, SQL exception translation, schema initialization, and rental transactions. |
| Domain | `domain` | Entities, field validators, and status enums, including the item state machine. |
| Infrastructure | `infrastructure` | Manages SQLite connections, delegates schema initialization to the repository layer, hashes and verifies passwords, and writes structured logs. |

`util.VerifyMapping` validates JDBC values before repositories construct domain objects. Transport and service classes do not execute SQL. `repository.SchemaInitializer` creates the tables and enables foreign-key enforcement on each application connection. All SQL statements live in the repository layer; infrastructure manages the connection lifecycle.

`UserService.register` and `login` validate credentials with `UserValidator` and use the infrastructure password hasher. Registration stores a bcrypt hash; the CLI then signs the user in. Login rejects missing or invalid hashes. The session supplies the owner ID for new listings and the renter ID for new rentals. Browse listings excludes the signed-in user’s items, and `ItemService.getRentableItemById` independently rejects self-rental and unavailable items. Owned-item lookups enforce ownership for delisting, relisting, and return confirmation.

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

For local runs without a path override, the application appends structured entries to `data/app.log`. Under Compose, `LOG_PATH` directs entries to `/app/logs/app.log` in the `rental-logs` volume. The logger creates missing parent directories. Log files are generated at runtime and should not be committed to Git. Entries contain a UTC timestamp, severity, event, and context fields. Successful actions and connection lifecycle events use `INFO`; validation and business rejections use `WARN`; database and unexpected failures use `ERROR`.

Field validation rules live in `ItemValidator`, `RentalValidator`, and `UserValidator`. Forms reuse these rules for field retries, while services enforce them again before saving. Validator failure logs include `entity`, `field`, and `error` without recording raw input. `InvalidInputException` carries the field name and error code from the validator to the logging handler. `ConsoleInput` logs invalid numeric input and rejected menu selections at `WARN` level with the `validation.failed` event and `field` and `error` context, displays a readable message, and retries. Parsing failures and out-of-range menu choices use distinct error codes. Successful rental logs include the relevant item, rental, and user IDs.

Pages log handled failures once; `MainMenu` displays propagated failures without logging them again. `Main` handles fatal startup, shutdown, and unexpected failures. If logging a successful save or login fails, the operation still succeeds and a warning is written to standard error. Saved changes remain in the database, and a successful login keeps the user authenticated; neither operation should be retried because of the logging failure. Other logging failures still cause the application to exit with a short standard-error message rather than repeatedly calling the failing logger. Exception-context formatting includes exception types, a stack location, and directly suppressed exceptions; it does not copy exception messages into logs.

Override the log destination with the `rental.log.path` Java system property, for example:

```bash
java -Drental.log.path=data/demo.log -jar rental-tracker.jar
```

The system property can be supplied with `-D` as above; tests also set it with `System.setProperty()` to use temporary log files. It takes priority over the `LOG_PATH` environment variable.

A filename without a directory, such as `-Drental.log.path=app.log`, writes the log in the current working directory.

Passwords and password hashes are not included in log entries. Successful logins write `INFO | user.logged_in` with the authenticated user’s `user_id`, after credentials have been verified and the session has been set. Authentication rejections use `WARN | auth.rejected` with codes such as `user.invalid_credentials` and `user.username_taken`. Tests check that authentication logs omit supplied passwords and stored hashes, and that exception-context formatting omits credential-bearing exception messages.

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
        REAL cost_per_day "NOT NULL; CHECK greater than or equal to 0"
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
CHECK (cost_per_day >= 0)
CHECK (status IN ('available', 'rented', 'unlisted'))

-- rentals
CHECK (status IN ('active', 'closed'))
```

Foreign keys use SQLite's default `NO ACTION` behavior; no cascading deletes are configured. Items are delisted through status changes rather than deleted. Integer primary keys are generated when omitted; only `users.id` explicitly uses `AUTOINCREMENT`.

`CURRENT_TIMESTAMP` supplies database defaults. The rental service explicitly supplies start and end times in `yyyy-MM-dd HH:mm` format using its clock. Timestamps are stored as text.

### Sample accounts and fresh databases

Use the included database for the complete sample inventory and rental history. To create only the four sample accounts in a separate fresh database, build the JAR, then run:

```bash
java -cp rental-tracker.jar SeedSampleUsers data/sample.db
```

The seed utility requires an interactive terminal and prompts privately for each account’s password. It hashes each password before storage; passwords are not supplied as command-line arguments. This command creates accounts, not item or rental fixtures. Add items through the application while signed in as their owners.

To populate passwordless legacy accounts without deleting their items or rentals, run the same seed command with the existing database path. It prompts for each passwordless account and missing sample account; accounts that already have passwords are unchanged. The operation is transactional.

New databases accept zero-cost items. Existing databases retain their original constraints: editing `SchemaInitializer` does not migrate an existing table. An older database with `cost_per_day > 0` needs a migration before it can store free listings.

### Demonstrate the multi-user flow

1. Register an account or log in as `liisa`, then list an item.
2. Exit and restart. Log in as `meelis`, browse listings, and rent that item.
3. Exit and restart as `liisa`. Confirm the return from the owner’s active-rental list.
4. Try a blank item name or a rental duration of zero. Check the readable rejection and corresponding `validation.failed` log entry.
5. Repeat the persistence check described above using the same Docker volume after rebuilding and replacing the container.

## Merge two populated databases

Build the JAR from the current checkout and run commands from the project root. Import runs without a login prompt and exits after printing the totals.

```bash
java -jar rental-tracker.jar <target.db> import <csv-directory>
java -jar rental-tracker.jar import <csv-directory>
```

The first form writes to the specified target. The second uses `DATABASE_PATH` or, if unset or blank, `data/rental-tracker.db`. The directory must contain all three CSV files. The source database stays separate.

### Try the included merge twice

Use a temporary copy to keep the [populated target](data/rental-tracker.db) available for another demonstration. Run these commands in the same shell.

```bash
demo=$(mktemp -d)
sqlite3 -readonly data/rental-tracker.db ".backup '$demo/target.db'"
java -jar rental-tracker.jar "$demo/target.db" import data/export/source-with-rejections
java -jar rental-tracker.jar "$demo/target.db" import data/export/source-with-rejections
sqlite3 "$demo/target.db" 'PRAGMA foreign_key_check;'
```

With the original target and [edited export](data/export/source-with-rejections), expect these totals across all three tables. The foreign key check should print no rows.

| Run | Inserted | Matched | Rejected |
| --- | ---: | ---: | ---: |
| First | 14 | 11 | 8 |
| Repeat | 0 | 25 | 8 |

The repeat finds all 25 valid records already present. Each rejection includes its file, line and reason. For example, `users.csv` line 7 has a blank username and `listed_items.csv` line 12 refers to missing owner 999. A blank return time on an active rental is valid. For a run without deliberate errors, use [source-csv](data/export/source-csv) on a fresh copy. [target-csv](data/export/target-csv) contains the target export.

### Export another database

Create a second database with `java -jar rental-tracker.jar data/source.db`, or use an existing populated source. Register users, list items and rent across accounts. Exit the app and pause writes during export so the three files describe the same data. The files include password hashes, so keep real exports private.

```bash
csv=$(mktemp -d)
sqlite3 -readonly -csv -cmd ".headers on" data/source.db 'SELECT id, username, password, created_at FROM users ORDER BY id;' > "$csv/users.csv"
sqlite3 -readonly -csv -cmd ".headers on" data/source.db 'SELECT item_id, owner_id, item_name, description, cost_per_day, status, created_at FROM listed_items ORDER BY item_id;' > "$csv/listed_items.csv"
sqlite3 -readonly -csv -cmd ".headers on" data/source.db 'SELECT rental_id, item_id, renter_id, start_time, end_time, returned_at, status FROM rentals ORDER BY rental_id;' > "$csv/rentals.csv"
```

To merge this export into another fresh copy, run the following in the same shell.

```bash
sqlite3 -readonly data/rental-tracker.db ".backup '$csv/target.db'"
java -jar rental-tracker.jar "$csv/target.db" import "$csv"
```

Use UTF-8 CSV with the exact filenames, column names and column order shown above. If a table is empty, supply a header-only file. SQLite can produce an empty file for a query with no rows.

### How records match

Source IDs only identify references within the export. [ImportService](src/main/java/service/ImportService.java) processes users, then items, then rentals in file order within each table. It maps each accepted source user and item ID to the local ID found or created. It translates `owner_id`, `item_id` and `renter_id` through those maps before matching dependent rows.

| Table | Fields used for matching | Why these fields |
| --- | --- | --- |
| `users` | `username` | Usernames are unique locally. The merge assumes the same username identifies the same person across both databases. Passwords may change. |
| `listed_items` | Local `owner_id`, `item_name`, `created_at` | The owner and creation time distinguish same-named listings. A change to price, description or status still matches the original listing. |
| `rentals` | Local `renter_id`, local `item_id`, `start_time` | The start time distinguishes repeat rentals by the same person. A return or change to the end time leaves the identity intact. |

For example, source user 3 is `liisa`, who has local ID 1. Her source item 2, the cordless drill, matches local item 1. Its local price stays 4 per day even though the export says 6. Source user 1, `kadi`, gets a new local ID despite the numeric collision.

These keys have limits. Renaming an item changes its identity, and two rentals of the same item by the same renter within one minute share a key. A single match is reused. Multiple local matches for an item or rental cause a rejection.

### Validation and failure handling

[CSVImportReader](src/main/java/transport/csv/CSVImportReader.java) parses the files before the write transaction. [ImportState](src/main/java/domain/ImportState.java) tracks each parsed row from `READ` through `MATCHED` or `NEW`, then validation and finally `REUSED` or `INSERTED`. A row can instead end as `REJECTED`.

- A blank `returned_at` becomes SQL `NULL` for an active rental. Closed rentals require a return time. Use `YYYY-MM-DD HH:MM` for rental times and `YYYY-MM-DD HH:MM:SS` for creation times.
- A new user's `password` is copied verbatim, including an empty string. Compatible bcrypt hashes allow login with the original password. Blank or incompatible credentials cannot authenticate. Matched users keep their local credentials.
- All other fields are required. A zero daily cost is valid. Invalid rows and unresolved references are rejected while later rows continue.

The merge only inserts rows. It leaves matched rows unchanged, including their status. All inserts share one transaction. A database failure before commit rolls back the run. A completed import exits with code 0 even with rejected rows. A failed import exits with code 1. Check the [application log](#logging) for `import.completed`, `import.rejected` and `import.failed`.

## Tests and coverage

```bash
# Run all tests
mvn test

# Run tests, build the JAR, and regenerate coverage
mvn clean verify
```

Open `target/site/jacoco/index.html` locally for the latest generated report. A snapshot is included at [docs/coverage/jacoco/index.html](docs/coverage/jacoco/index.html); open it locally if your Git host displays its HTML source.

Tests cover repository operations and constraints, authentication, service ownership rules and state transitions, zero-cost listings, mapping failures, console navigation and EOF, startup, and transaction rollback. Unauthorized-return tests verify that both rental and item state remain unchanged. Listing tests also cover owner-lookup failures and items delisted after the rental form opens. They use temporary SQLite files and repository-created ordinary fixtures. Persisted results are checked with direct SQL where applicable. Deliberately malformed tables and triggers exercise failure paths.

The import tests merge into a populated temporary SQLite database, check remapped references and unchanged local fields with SQL, then compare full table snapshots across repeated imports. They also cover invalid CSV rows, ambiguous matches, CLI output, login with imported credentials and per-row logging. SQLite triggers force insert failures at each table so the tests can verify that the entire merge rolls back.

Failure-injection tests use JDBC proxy wrappers around real SQLite connections to simulate lookup, close, and auto-commit restoration failures. Some transport tests also override services to exercise defensive exception handling that form validation normally prevents. These are test doubles; core persistence and business-rule tests use real SQLite. This distinction should be disclosed when reviewing the project's “never a mock” requirement.

Logging tests check formatting, appending, filename-only paths, directory/file failures, exception context, and omission of credential markers from exception messages. Input tests also verify the log level, event, field, error code, and exactly one entry per rejection. A regression test verifies that a log-write failure after saving still reports success and leaves exactly one item in SQLite. Tests that override `rental.log.path` use temporary destinations and restore the property afterward; the filename-only test uses a unique filename in the working directory and deletes it in a `finally` block. Other tests may still append to the default log. Tests changing system streams or properties should run sequentially.

`ConfigurationEnvironmentTest` uses separate JVMs with controlled environment variables to verify database and log path defaults, blank values, and configuration precedence. Each process writes its test log to a temporary directory and contributes to the JaCoCo report.

The latest verified suite contains **231 passing tests**, with no failures, errors, or skipped tests. The refreshed JaCoCo snapshot shows **100% instruction, line, branch, method, class, and complexity coverage**. Coverage confirms execution, not completeness of assertions.

`TerminalIntegrationTest` launches the application and account seeder in a real pseudo-terminal, using the `script` utility on macOS or Linux. This tests Java console input and verifies that passwords are not echoed. Ensure `script` is available on the test runner (on Linux it is typically supplied by util-linux). These tests use temporary databases and append their child-JVM JaCoCo data to the test run's report. The remaining tests use normal JUnit input and temporary SQLite databases. Run tests sequentially because some replace system streams and properties.

After changing code or tests, run `mvn clean verify` and refresh the committed snapshot:

```bash
mkdir -p docs/coverage/jacoco
cp -R target/site/jacoco/. docs/coverage/jacoco/
```

## Continuous integration

[Java CI](.github/workflows/ci.yml) runs on pushes to every branch containing the workflow and on pull requests. The `build-and-test` job runs on Ubuntu and performs these steps in order:

1. Check out the repository.
2. Set up Temurin Java 21 and restore the Maven dependency cache when available. Maven downloads missing dependencies.
3. Run `mvn --batch-mode clean verify` to compile, run the full test suite in that checkout, package the JAR, and generate JaCoCo coverage. A failing test fails the job.
4. Upload `target/site/jacoco/` as the `coverage-report` artifact after verification succeeds. A missing report fails the upload step.

To download coverage, open **Actions → Java CI → a successful run → Summary → Artifacts → coverage-report**. Extract the download and open `index.html`. The artifact does not automatically update the coverage snapshot in the repository.

### Required checks on main

Configure branch protection in GitHub repository settings, separately from the workflow file. The repository files alone do not enforce these rules. The required configuration is:

- Changes to `main` must arrive through a pull request.
- `build-and-test` must pass before merging.
- Bypassing these requirements is disabled, including for administrators.

A required approving review is optional for the solo CI project. Pull requests show the check's status without opening the run logs.

To demonstrate enforcement, push a deliberately failing test on a PR branch, confirm that the check is red and merging is blocked, then fix the test and push again. Keep both commits as evidence. The workflow runs the integrated multi-user test suite, including authentication, ownership, logging, environment configuration, and terminal integration tests.
