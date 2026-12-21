# STOCK SERVICE :office:

## Requirements for running :runner:
- Java 21
- Gradle

## Requirements for development :construction_worker:
- liquibase CLI
- Java 21
- Gradle

## Running the projects :beers:

### Migrating database
The migration will happen when we start the application.

This can be done either using gradle `gradle bootRun` or starting it from the IDE.

### Generate changeLog
When adding entities or changing entities you'll need to generate the changelog.

Using the liquibase CLI we can easily do that.

`liquibase --changelog-file=db-changelog.yml --url=jdbc:postgresql://localhost:5432/stock--u
sername=postgres --password=postgres generate-changelog`

For more information: [liquibase generate changelog](https://docs.liquibase.com/commands/snapshot/generate-changelog.html)

### Hitting the endpoints :facepunch:

See swagger `http://localhost:8080` when running locally or `https://smrbo-stock-service-dev.one-shop-backoffice.np-nuuazure.dk/swagger-ui/index.html`
