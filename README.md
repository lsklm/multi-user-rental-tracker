# Rental tracker
Developers: Marlon Inno, Siim West

## Build, run, test
- Build: `mvn clean package`
- Run: `java -jar rental-tracker.jar`
- Test: `mvn test`
- Coverage report: `mvn clean verify`

## Item service
`ItemService` creates available listings for the current owner, retrieves item
details and inventory (including unlisted items), and filters available/rented
items. Items with active rentals remain in the rented list even when delisted.
Delisting preserves rental history. Relisting is blocked while an active
rental exists; returning a delisted item keeps it unlisted until explicitly relisted.
Item service integration tests use isolated temporary SQLite files.