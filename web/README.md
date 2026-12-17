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
- Opne <http://localhost:8080>. Stopp appen med **Ctrl+C** i terminalen.
- I `dev`-profilen blir det laga testbrukarar og demodata når databasen er tom:

| Brukar | Passord | Ser |
|---|---|---|
| `admin` | `admin` | alt, også admin-sidene og simulatoren |
| `formann` | `formann123` | berre Storgata 1 |
| `formann2` | `formann123` | berre Fjordvegen 8 |

## Simulator

Logg inn som admin og gå til **Simulator** (`/dev/sim`):

1. Trykk «Bruk i simulatoren» på ein mottakar.
2. Set beaconar til «Her» eller «Borte».
3. Spol klokka fram med «+16 min» for å sjå dro-regelen verke.

Nedst på sida står fleire ting du kan prøve. Simulatoren finst berre i `dev`-profilen.

## Nullstill databasen

```powershell
docker compose down -v
```

Kommandoen slettar Postgres-containeren og alle data. Neste gong appen startar, blir demodata laga på nytt.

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
| `src/main/java/no/ezreg/site` | arbeidsplassar og tilgangssjekken (`WorksiteAccess`) |
| `src/main/java/no/ezreg/worker` | arbeidarar, beaconar og kven som har kva beacon |
| `src/main/java/no/ezreg/receiver` | ESP32-mottakarar og nøklane deira |
| `src/main/java/no/ezreg/ingest` | API-et ESP32 sender til (`POST /api/v1/ingest`) |
| `src/main/java/no/ezreg/visit` | reglane for kom og dro (`VisitService`) |
| `src/main/java/no/ezreg/dashboard` | oversikta, historikken og varsla til formannen |
| `src/main/java/no/ezreg/admin` | admin-sidene |
| `src/main/java/no/ezreg/sim` | simulatoren og demodata (berre i dev) |
| `src/main/java/no/ezreg/retention` | slettar data 6 månader etter at eit prosjekt er avslutta |
| `src/main/java/no/ezreg/web` | startsida og hjelpeklassar (formatering, CSV) |
| `src/main/resources/db/migration` | SQL-migrasjonar (`V1__...sql`, `V2__...sql`). Ein migrasjon som er køyrd, skal aldri endrast, så lag heller ein ny. |
| `src/main/resources/templates` | Thymeleaf-sider |
