# EzReg – nettside og backend

Spring Boot 4 (Java 21), Thymeleaf, Spring Security, PostgreSQL og Flyway. Heile planen står i [../PLAN.md](../PLAN.md).

## Det du treng

- JDK 21 eller nyare
- Docker Desktop, som må vere starta

Du treng ikkje installere Maven, for `mvnw` lastar det ned sjølv.

## Køyr appen

```powershell
.\mvnw spring-boot:run
```

- Spring startar Postgres frå `compose.yaml` automatisk og køyrer Flyway-migrasjonane.
- Opne <http://localhost:8080> og logg inn med `admin` / `admin`. Denne brukaren blir laga berre i `dev`-profilen og berre når databasen er tom.

## Køyr testane

```powershell
.\mvnw test
```

Testane startar sin eigen Postgres i Docker med Testcontainers.

## Mappestruktur

| Mappe | Innhald |
|---|---|
| `src/main/java/no/ezreg/config` | Spring Security og anna oppsett |
| `src/main/java/no/ezreg/user` | brukarar (admin og formenn) og innlogging |
| `src/main/java/no/ezreg/web` | kontrollarar for nettsidene |
| `src/main/resources/db/migration` | SQL-migrasjonar (`V1__...sql`, `V2__...sql`). Ein migrasjon som er køyrd, skal aldri endrast, så lag heller ein ny. |
| `src/main/resources/templates` | Thymeleaf-sider |
