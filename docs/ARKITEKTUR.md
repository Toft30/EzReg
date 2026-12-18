# EzReg – korleis koden heng saman

Dette dokumentet forklarer backend og nettside i `web/`. Les det med koden open ved sida av. Filnamna er lenker.

Innhald:

1. [Det store biletet](#1-det-store-biletet)
2. [Laga i ein Spring-app](#2-laga-i-ein-spring-app)
3. [Spring-omgrep du treng](#3-spring-omgrep-du-treng)
4. [Datamodellen](#4-datamodellen)
5. [Flyt 1: ESP32 sender ei melding](#5-flyt-1-esp32-sender-ei-melding)
6. [Flyt 2: dro-regelen](#6-flyt-2-dro-regelen)
7. [Flyt 3: formannen opnar oversikta](#7-flyt-3-formannen-opnar-oversikta)
8. [Tryggleik: innlogging og tilgang](#8-tryggleik-innlogging-og-tilgang)
9. [Simulatoren](#9-simulatoren)
10. [Pakke for pakke](#10-pakke-for-pakke)
11. [Innstillingar og profilar](#11-innstillingar-og-profilar)
12. [Testane](#12-testane)
13. [«Eg vil endre X – kvar gjer eg det?»](#13-eg-vil-endre-x--kvar-gjer-eg-det)
14. [Spørsmål til deg sjølv](#14-spørsmål-til-deg-sjølv)

---

## 1. Det store biletet

```mermaid
flowchart LR
    B["FeasyBeacon<br/>(på arbeidaren)"] -- BLE iBeacon --> E["ESP32-S3<br/>(på plassen)"]
    E -- "HTTPS + nøkkel<br/>POST /api/v1/ingest<br/>(LTE-M)" --> S["Spring Boot-app<br/>(web/)"]
    SIM["Simulator<br/>/dev/sim"] -. "same HTTP-kall" .-> S
    S <--> DB[("PostgreSQL")]
    F["Formann<br/>(nettlesar)"] -- "innlogging<br/>HTML-sider" --> S
    A["Admin<br/>(de to)"] -- "admin-sider" --> S
```

Appen har **to «dører»**:

| Dør | Kven brukar ho | Korleis dei blir kjende att | Kva dei får tilbake |
|---|---|---|---|
| `/api/**` | ESP32 og simulatoren | ein nøkkel i headeren `Authorization: Bearer ezr_…` | JSON |
| alt anna (`/`, `/site/…`, `/admin/…`) | menneske i nettlesaren | brukarnamn og passord, så ein økt (cookie) | HTML-sider |

---

## 2. Laga i ein Spring-app

Koden er delt i lag. Kvart lag snakkar berre med laget under seg.

```mermaid
flowchart TB
    subgraph Web["Weblag – tek imot HTTP"]
        C1["@Controller / @RestController<br/>IngestController, DashboardController,<br/>AdminController, HomeController"]
        T["Thymeleaf-malar<br/>templates/*.html"]
    end
    subgraph Svc["Tenestelag – reglane"]
        S1["@Service<br/>IngestService, VisitService,<br/>DashboardService, AdminService,<br/>ReceiverService, WorksiteAccess"]
    end
    subgraph Data["Datalag – lagring"]
        R["Repository (interface)<br/>VisitRepository, ReceiverRepository …"]
        En["@Entity<br/>Visit, Receiver, Worker …"]
    end
    DB[("PostgreSQL<br/>tabellane frå Flyway")]

    C1 --> S1 --> R --> DB
    C1 --> T
    R -. "les/skriv" .-> En
```

**Tommelfingerregel:**
- **Kontrollaren** tek imot førespurnaden, hentar ut parametrar og vel kva side som skal visast. Han skal ha lite logikk.
- **Tenesta** inneheld reglane («er dette eit nytt besøk?», «har personen dratt?»), og det er her transaksjonane er.
- **Repositoryet** hentar og lagrar entitetar. Spring skriv sjølve SQL-en for deg.
- **Entiteten** er ein Java-klasse som svarar til éin tabell.

---

## 3. Spring-omgrep du treng

| Omgrep | Kva det betyr | Døme i koden |
|---|---|---|
| **Bean** | Eit objekt som Spring lagar og passar på. Det finst berre éitt av kvar. | alle klassar med `@Service`, `@Controller`, `@Component`, `@Configuration` |
| **Dependency injection** | Du lagar ikkje objekta sjølv med `new`. Du ber om dei i konstruktøren, og Spring sender dei inn. | `IngestService(ReceiverRepository receivers, …)` |
| `@Entity` | Klassa svarar til ein tabell. Felta svarar til kolonnar. | [Visit.java](../web/src/main/java/no/ezreg/visit/Visit.java) |
| `@ManyToOne` | Ein peikar til ein annan tabell (fremmendnøkkel). | `Visit.worker` → `worker_id` |
| `JpaRepository` | Eit interface der Spring lagar implementasjonen. Metodenamn som `findByMinor` blir til SQL av seg sjølv. | [BeaconRepository.java](../web/src/main/java/no/ezreg/worker/BeaconRepository.java) |
| `@Query` | Når metodenamnet blir for langt, skriv du spørjinga sjølv i JPQL (SQL med klasse- og feltnamn). | `VisitRepository.findOpen` |
| `@Transactional` | Alt i metoden skjer som éin bolk: anten blir alt lagra, eller ingenting. Endringar på entitetar blir lagra **automatisk** når metoden er ferdig, utan at du kallar `save()`. | `IngestService.ingest` |
| `@GetMapping` / `@PostMapping` | Knyter ein URL til ein metode. | `@GetMapping("/site/{id}")` |
| `@PathVariable` / `@RequestParam` | Hentar verdiar frå URL-en (`/site/{id}`) eller frå skjema og spørjestreng (`?from=…`). | `DashboardController.history` |
| `@RequestBody` + `@Valid` | Gjer JSON om til eit Java-objekt og sjekkar reglane (`@NotNull`, `@Max` …). Er noko feil, blir svaret 400. | `IngestController.ingest` |
| `Model` | Ein «sekk» med verdiar som Thymeleaf-malen kan bruke. | `model.addAttribute("o", …)` |
| `@Scheduled` | Metoden køyrer av seg sjølv med jamne mellomrom. | `DepartureJob.run` (kvart minutt) |
| **Profil** | Eit sett med innstillingar som berre gjeld i eitt miljø, t.d. `dev`. | `@Profile("dev")` på simulatoren |
| **Flyway** | Køyrer SQL-filene i `db/migration` i rekkjefølgje, éin gong kvar. | `V1__app_user.sql`, `V2__domain.sql` |
| **Thymeleaf** | HTML-malar med `th:`-attributt som blir fylte med data på serveren. | `th:text="${p.workerName}"` |

> **Viktig om `@Transactional`:** I `Visit.seen()` blir berre eit felt endra (`lastSeenAt = at`), og ingen kallar `save()`. Endringa blir likevel lagra, fordi `Visit` vart henta inne i ein transaksjon. Hibernate ser då at objektet har endra seg og skriv det til databasen når transaksjonen er ferdig. Dette blir kalla *dirty checking*.

---

## 4. Datamodellen

Tabellane blir laga av [V1__app_user.sql](../web/src/main/resources/db/migration/V1__app_user.sql) og [V2__domain.sql](../web/src/main/resources/db/migration/V2__domain.sql).

```mermaid
erDiagram
    app_user ||--o{ worksite_foreman : "er formann på"
    worksite ||--o{ worksite_foreman : "har formenn"
    worksite ||--o{ receiver : "har"
    worksite ||--o{ visit : "har"
    worker   ||--o{ visit : "har"
    beacon   |o--o{ visit : "vart sett med"
    worker   ||--o{ beacon_assignment : "har hatt"
    beacon   ||--o{ beacon_assignment : "har vore hos"

    app_user {
        bigint id
        string username
        string password_hash
        string role "ADMIN eller FOREMAN"
    }
    worksite {
        bigint id
        string name
        bool active
        timestamptz ended_at "styrer sletting"
    }
    worker {
        bigint id
        string name
        string company
        string phone
    }
    beacon {
        bigint id
        int major
        int minor "unik"
        int battery_pct
        timestamptz last_seen_at
    }
    beacon_assignment {
        bigint id
        timestamptz valid_from
        timestamptz valid_to "tom = har han no"
    }
    receiver {
        bigint id
        string name
        string key_hash "SHA-256"
        timestamptz last_heard_at
        long last_seq
        int min_rssi
        string power
    }
    visit {
        bigint id
        timestamptz arrived_at "kom"
        timestamptz last_seen_at
        timestamptz left_at "dro, tom = på plass"
    }
```

**Tre ting å leggje merke til:**

1. **`visit` er sjølve registreringa.** Ein rad er éin «kom» og éin «dro». Så lenge `left_at` er tom, er personen på plassen. Ein unik indeks (`visit_one_open`) sørgjer for at ein arbeidar aldri kan ha to opne besøk på same plass.
2. **`beacon_assignment` har ein periode** (`valid_from`, `valid_to`). Når ein beacon blir flytt til ein annan arbeidar, blir den gamle raden avslutta og ein ny laga. Historikken viser då framleis rett person.
3. **Vi lagrar ikkje kvar observasjon.** Kvar melding oppdaterer berre `last_seen_at` på det opne besøket. Slik lagrar vi minst mogleg, som GDPR krev.

---

## 5. Flyt 1: ESP32 sender ei melding

Dette er den viktigaste flyten i appen. Følg han i koden.

```mermaid
sequenceDiagram
    autonumber
    participant ESP as ESP32 / simulator
    participant F as ReceiverKeyFilter
    participant C as IngestController
    participant I as IngestService
    participant V as VisitService
    participant DB as PostgreSQL

    ESP->>F: POST /api/v1/ingest<br/>Authorization: Bearer ezr_…<br/>{seq, sentAt, device, sightings[]}
    F->>F: SHA-256 av nøkkelen
    F->>DB: finn receiver med key_hash (og enabled)
    alt ingen treff
        F-->>ESP: 401 Unauthorized
    end
    F->>C: innlogga som ReceiverPrincipal(receiverId)
    C->>C: JSON → IngestRequest, @Valid sjekkar felta (feil → 400)
    C->>I: ingest(receiverId, request)
    Note over I: @Transactional – alt under er éin bolk
    I->>DB: hent receiver
    I->>I: same seq som sist? → svar "duplicate", stopp
    I->>I: receiver.recordContact(...) – sist høyrt, batteri, straum
    loop for kvar sighting
        I->>I: for svakt signal (rssi < min_rssi)? → ignorer
        I->>DB: finn beacon med minor (og rett major)
        I->>DB: finn kven som har beaconen no (beacon_assignment)
        I->>V: recordSighting(plass, arbeidar, beacon, firstSeen, lastSeen)
        V->>DB: ope besøk? → oppdater last_seen<br/>elles → nytt besøk ("kom")
    end
    I->>V: closeDeparted(plass) – dro-regelen
    I-->>ESP: 200 {serverTime, accepted, ignored, duplicate}
```

**Filene, i rekkjefølgje:**

| # | Fil | Kva skjer |
|---|---|---|
| 1 | [SecurityConfig.java](../web/src/main/java/no/ezreg/config/SecurityConfig.java) – `apiSecurity` | Seier at `/api/**` skal gjennom `ReceiverKeyFilter`, utan økt og utan CSRF |
| 2 | [ReceiverKeyFilter.java](../web/src/main/java/no/ezreg/ingest/ReceiverKeyFilter.java) | Les nøkkelen, hashar han og slår opp mottakaren |
| 3 | [ReceiverKeys.java](../web/src/main/java/no/ezreg/receiver/ReceiverKeys.java) | Lagar nye nøklar og hashar dei |
| 4 | [IngestRequest.java](../web/src/main/java/no/ezreg/ingest/IngestRequest.java) | Forma på meldinga, med valideringsreglar |
| 5 | [IngestController.java](../web/src/main/java/no/ezreg/ingest/IngestController.java) | Tek imot og sender vidare. Tre linjer logikk. |
| 6 | [IngestService.java](../web/src/main/java/no/ezreg/ingest/IngestService.java) | Går gjennom observasjonane |
| 7 | [VisitService.java](../web/src/main/java/no/ezreg/visit/VisitService.java) – `recordSighting` | Avgjer om det er eit nytt besøk eller eit framhald |

**Kvifor SHA-256 og ikkje bcrypt for nøklane?** Passord blir valde av menneske og er lette å gjette, så dei treng ein *treg* hash (bcrypt). Nøklane er 192 bit med reint tilfeldig innhald og kan ikkje gjettast. Då held ein rask hash, og ESP-en kan sende ofte utan at serveren blir treg.

**Kvifor `seq`?** På mobilnett kan svaret frå serveren forsvinne sjølv om meldinga kom fram. Då sender ESP-en same melding ein gong til. Med same `seq` veit serveren at han alt har teke imot ho.

---

## 6. Flyt 2: dro-regelen

Regelen ligg i `VisitService.closeDeparted` og blir køyrd på to stader:
- etter kvar melding (i `IngestService`)
- kvart minutt av [DepartureJob.java](../web/src/main/java/no/ezreg/visit/DepartureJob.java)

**Regelen:** eit ope besøk blir lukka når

```
(sist høyrt frå mottakaren) − (sist sett beaconen) ≥ 15 min
```

Då blir `left_at = last_seen_at`, altså tidspunktet personen sist vart sett.

Det smarte er at **«sist høyrt» berre veks når mottakaren faktisk sender**. Er han fråkopla, står tida stille, og ingen blir registrerte som dratt. Det trengst ingen eigen kode for «er mottakaren fråkopla?».

```mermaid
gantt
    dateFormat HH:mm
    axisFormat %H:%M
    title Døme: Kari og mottakaren «Brakkerigg»
    section Beacon (Kari)
    Sett                 :done, 07:00, 09:30
    Borte (tur til bilen) :crit, 09:30, 09:40
    Sett att             :done, 09:40, 14:00
    Borte (heim)          :crit, 14:00, 15:00
    section Mottakar
    Sender kvart minutt  :active, 07:00, 15:00
```

| Tid | Kva skjer | Resultat |
|---|---|---|
| 07:00 | Kari blir sett for første gong | nytt besøk, `arrived_at = 07:00` |
| 09:30–09:40 | Borte i 10 min | 10 < 15, så besøket held fram |
| 14:00 | Sist sett | `last_seen_at = 14:00` |
| 14:15 | Mottakaren sender, men ser ikkje Kari: 14:15 − 14:00 = 15 min | besøket blir lukka, `left_at = 14:00` |

**Om mottakaren hadde vore fråkopla frå 13:50 til 15:30:** Medan han var borte, stod «sist høyrt» på 13:50, så ingenting skjedde. Klokka 15:30 kjem han tilbake og sender. Då blir 15:30 − 14:00 ≥ 15 min, og `left_at` blir sett til 14:00. Svaret blir altså rett, berre litt forseinka.

**Fleire mottakarar på same plass:** `ReceiverRepository.oldestLastHeard` brukar den mottakaren som *sist vart høyrd frå for lengst sidan*. Er éin av dei fråkopla, blir altså ingen registrerte som dratt. Det er den forsiktige varianten.

**Seine data (bufra meldingar):** `recordSighting` handterer meldingar som kjem i feil rekkjefølgje:
- Data som er eldre enn eit avslutta besøk, blir ignorerte.
- Viser seine data at personen var der under 15 min etter at hen sist vart sett, blir det avslutta besøket opna att (`reopen`).

---

## 7. Flyt 3: formannen opnar oversikta

```mermaid
sequenceDiagram
    autonumber
    participant N as Nettlesar
    participant Sec as Spring Security
    participant DC as DashboardController
    participant WA as WorksiteAccess
    participant DS as DashboardService
    participant T as Thymeleaf (site.html)

    N->>Sec: GET /site/1 (med cookie)
    Sec->>Sec: innlogga? Nei → redirect /login
    Sec->>DC: ja, brukar "formann"
    DC->>WA: require(1, auth)
    WA-->>DC: admin? ok. Formann på plass 1? ok. Elles 403
    DC->>DS: overview(1)
    DS-->>DC: Overview(present, alerts, receivers)
    DC->>T: model: site, o
    T-->>N: HTML
    loop kvart 30. sekund (refresh.js)
        N->>DC: GET /site/1/now
        DC-->>N: berre «på plass no»-delen (th:fragment="now")
    end
```

**Filer:**
- [DashboardController.java](../web/src/main/java/no/ezreg/dashboard/DashboardController.java): oversikt, auto-oppdatering, historikk og CSV
- [DashboardService.java](../web/src/main/java/no/ezreg/dashboard/DashboardService.java): byggjer lista over kven som er der, og varsla
- [site.html](../web/src/main/resources/templates/site.html) og [history.html](../web/src/main/resources/templates/history.html): malane
- [refresh.js](../web/src/main/resources/static/js/refresh.js): hentar delen `now` på nytt
- [Fmt.java](../web/src/main/java/no/ezreg/web/Fmt.java): gjer tider om til norsk tid (`${@fmt.time(...)}` i malane)

**Varsla** blir rekna ut kvar gong sida blir vist, og ingenting blir lagra:

| Varsel | Når | Nivå |
|---|---|---|
| Mottakar fråkopla | ikkje høyrt frå på over 5 min | raud |
| Mottakar har aldri vore i kontakt | `last_heard_at` er tom | gul |
| Mottakar på batteri | `power = BATTERY` | gul |
| Lite batteri på mottakar | under 20 % | raud |
| Lite batteri på beacon | under 20 %, for beaconar sett på plassen siste 14 dagar | gul |

**Merk:** I entitetane er `@ManyToOne` henta med ein gong (eager), og `spring.jpa.open-in-view=false`. Difor lagar tenestene enkle `record`-objekt (`PresentRow`, `HistoryRow`) til malane, i staden for å sende entitetane rett dit. Då kan ikkje malane by på overraskingar med databaseoppslag etter at transaksjonen er ferdig.

---

## 8. Tryggleik: innlogging og tilgang

[SecurityConfig.java](../web/src/main/java/no/ezreg/config/SecurityConfig.java) har **to filterkjeder**:

```mermaid
flowchart TD
    R[Førespurnad] --> Q{"Startar URL-en<br/>med /api/?"}
    Q -- ja --> A1["apiSecurity (@Order 1)<br/>ReceiverKeyFilter<br/>ingen økt, ingen CSRF<br/>krev ROLE_RECEIVER"]
    Q -- nei --> W1["webSecurity (@Order 2)<br/>skjemainnlogging, økt, CSRF"]
    W1 --> W2{"Kva URL?"}
    W2 -- "/login, /css, /js,<br/>/actuator/health" --> Open[open for alle]
    W2 -- "/admin/**, /dev/**" --> Adm[krev ROLE_ADMIN]
    W2 -- "alt anna" --> Auth[krev innlogging]
    Auth --> WA["+ WorksiteAccess.require()<br/>i kvar kontrollar som tek ein plass-id"]
```

**Brukarar og passord:**
- [AppUser.java](../web/src/main/java/no/ezreg/user/AppUser.java) er brukaren, og [DbUserDetailsService.java](../web/src/main/java/no/ezreg/user/DbUserDetailsService.java) er den Spring Security spør ved innlogging.
- Passorda blir lagra med bcrypt, til dømes `{bcrypt}$2a$10$…`. Prefikset gjer at vi seinare kan byte til argon2 utan å øydeleggje dei gamle passorda.
- [AdminBootstrap.java](../web/src/main/java/no/ezreg/user/AdminBootstrap.java) lagar den første admin-brukaren, men berre om `ezreg.bootstrap-admin.password` er sett. Det er han berre i `dev`.

**Kvifor ein eigen `WorksiteAccess` og ikkje berre URL-reglar?** URL-reglane veit ikkje kven som er formann *kvar*. Difor ligg sjekken i eitt tenestelag som alle kontrollarane brukar. Ein formann får 403 også på ein plass-id som ikkje finst, slik at han ikkje kan prøve seg fram til kva plassar som finst.

**CSRF:** Alle `<form th:action=…>` får eit skjult `_csrf`-felt av Thymeleaf automatisk. Det hindrar at ei anna nettside kan sende skjema i namnet ditt. API-et treng ikkje CSRF, fordi det ikkje brukar cookies.

---

## 9. Simulatoren

```mermaid
flowchart LR
    UI["/dev/sim<br/>sim.html"] -- "knappar (POST)" --> SC[SimulatorController]
    SC --> SS[SimulatorService<br/>tilstand i minnet]
    SS -- "ekte HTTP<br/>RestClient" --> API["/api/v1/ingest"]
    SS -- "+16 min" --> MC["MutableClock<br/>(spolar tida)"]
    SS -- "kvart minutt<br/>@Scheduled" --> API
```

- [SimulatorService.java](../web/src/main/java/no/ezreg/sim/SimulatorService.java) hugsar kva beaconar som er «her» per mottakar, og sender **ekte HTTP-kall** til appen sjølv. Då testar simulatoren heile vegen, også nøkkelsjekken.
- Når ein mottakar blir teken i bruk i simulatoren, får han **ny nøkkel**. Simulatoren må kjenne nøkkelen i klartekst, men databasen har berre hashen.
- [MutableClock.java](../web/src/main/java/no/ezreg/time/MutableClock.java): All kode spør `Clock`-beanen kva tid det er, aldri `Instant.now()` direkte. I `dev` og i testane er klokka ei `MutableClock` som kan spolast fram. Dette er knepet som gjer at «+16 min» verkar.
- [DevDataSeeder.java](../web/src/main/java/no/ezreg/sim/DevDataSeeder.java) lagar demodata i ein tom database.
- Alt dette har `@Profile("dev")` og finst ikkje i drift.

---

## 10. Pakke for pakke

```
web/src/main/java/no/ezreg/
├── EzregApplication.java      startpunktet (main), slår på @Scheduled og innstillingar
├── config/                    oppsett
│   ├── SecurityConfig         dei to filterkjedene + passord-encoder
│   ├── ClockConfig            vel vanleg klokke eller MutableClock
│   └── EzregProperties        alle ezreg.*-innstillingar samla i éin record
├── user/                      innlogging
│   ├── AppUser, Role          brukar og rolle (ADMIN | FOREMAN)
│   ├── AppUserRepository
│   ├── DbUserDetailsService   koplar databasen til Spring Security
│   └── AdminBootstrap         første admin i dev
├── site/                      arbeidsplassar
│   ├── Worksite               entitet, med formenn (ManyToMany)
│   ├── WorksiteRepository     inkl. foremanHasAccess
│   └── WorksiteAccess         ★ den einaste tilgangssjekken
├── worker/                    arbeidarar og beaconar
│   ├── Worker, Beacon, BeaconAssignment
│   └── …Repository
├── receiver/                  ESP32-mottakarar
│   ├── Receiver, PowerSource
│   ├── ReceiverRepository     inkl. oldestLastHeard (brukt av dro-regelen)
│   ├── ReceiverKeys           lagar og hashar nøklar
│   └── ReceiverService        lag mottakar, ny nøkkel, sperr
├── ingest/                    API-et for ESP32
│   ├── IngestRequest/Response meldingsformatet
│   ├── ReceiverKeyFilter      nøkkelsjekken
│   ├── ReceiverPrincipal      "kven" som kallar API-et
│   ├── IngestController
│   └── IngestService          ★ tek imot ei melding
├── visit/                     kom og dro
│   ├── Visit                  entitet
│   ├── VisitRepository
│   ├── VisitService           ★ reglane for kom og dro
│   └── DepartureJob           køyrer dro-regelen kvart minutt
├── dashboard/                 det formannen ser
│   ├── DashboardService       oversikt, varsel, historikk
│   ├── DashboardController
│   └── Alert
├── admin/                     admin-sidene
│   ├── AdminService           all endring av data
│   └── AdminController
├── sim/                       berre dev
│   ├── SimulatorService, SimulatorController
│   └── DevDataSeeder
├── retention/
│   └── RetentionJob           slettar avslutta plassar etter 6 mnd (kl. 03 kvar natt)
├── time/
│   └── MutableClock
└── web/
    ├── HomeController         / og /login
    ├── Fmt                    formatering av tid (brukt i malane som @fmt)
    └── Csv                    CSV-nedlasting til Excel
```

★ = dei tre filene det er viktigast å forstå.

**Malar** (`web/src/main/resources/templates/`):
- `fragments.html`: felles `<head>`, meny og meldingar. Blir henta inn med `th:replace="~{fragments :: header}"`.
- `index.html`, `site.html`, `history.html`: formann
- `admin/*.html`: admin
- `dev/sim.html`: simulatoren
- `error/403.html`, `error/404.html`: feilsider. Spring Boot finn dei av seg sjølv ut frå namnet.

---

## 11. Innstillingar og profilar

[application.properties](../web/src/main/resources/application.properties) gjeld alltid. [application-dev.properties](../web/src/main/resources/application-dev.properties) kjem i tillegg når profilen `dev` er aktiv. Det er han når du køyrer `.\mvnw spring-boot:run`, fordi det er sett opp i `pom.xml`.

| Innstilling | Standard | Kva |
|---|---|---|
| `ezreg.leave-after` | `15m` | dro-regelen |
| `ezreg.receiver-offline-after` | `5m` | når ein mottakar blir rekna som fråkopla |
| `ezreg.low-battery-pct` | `20` | grense for batterivarsel |
| `ezreg.retention` | `P6M` | kor lenge data blir tekne vare på etter avslutta prosjekt |
| `ezreg.display-zone` | `Europe/Oslo` | tidssone på sidene. Databasen lagrar alltid UTC. |
| `ezreg.clock.mutable` | `false` (dev: `true`) | om klokka kan spolast |
| `ezreg.bootstrap-admin.*` | – (dev: admin/admin) | første admin-brukar |
| `spring.jpa.hibernate.ddl-auto` | `validate` | Hibernate *sjekkar* tabellane, men endrar dei aldri. Det gjer Flyway. |

Alle `ezreg.*`-verdiane blir lesne inn i [EzregProperties.java](../web/src/main/java/no/ezreg/config/EzregProperties.java), og tenestene får dei i konstruktøren.

---

## 12. Testane

Alle testane brukar ein **ekte Postgres** som Testcontainers startar i Docker. Felles oppsett ligg i [IntegrationTest.java](../web/src/test/java/no/ezreg/IntegrationTest.java), som tømmer databasen før kvar test.

| Testklasse | Kva han passar på |
|---|---|
| [IngestAndDepartureTests](../web/src/test/java/no/ezreg/IngestAndDepartureTests.java) | nøkkel (401), validering (400), kom, 15-minuttsregelen, tur til bilen, fråkopla mottakar, nytt besøk, seq som kjem to gonger, minste RSSI |
| [AccessTests](../web/src/test/java/no/ezreg/AccessTests.java) | formann A ser ikkje plass B (403), admin ser alt |
| [SecurityTests](../web/src/test/java/no/ezreg/SecurityTests.java) | innlogging, bcrypt |
| [RetentionTests](../web/src/test/java/no/ezreg/RetentionTests.java) | sletting etter 6 månader |

Kjenneteikn ved testane:
- `MockMvc` sender HTTP-kall til appen utan å starte ein ekte server.
- `mutableClock().advance(...)` spolar tida.
- [TestData.java](../web/src/test/java/no/ezreg/TestData.java) lagar data gjennom dei same tenestene som admin-sidene brukar.

**Prøv:** endre `>= 0` til `> 0` i `closeDeparted` og køyr `.\mvnw test`. Kva test feilar, og kvifor? Endre det tilbake etterpå.

---

## 13. «Eg vil endre X – kvar gjer eg det?»

| Eg vil … | Gjer slik |
|---|---|
| leggje til ein kolonne | ny fil `V3__….sql` (**aldri endre V1/V2**) + nytt felt i entiteten |
| endre regelen for dro | `VisitService.closeDeparted` + test i `IngestAndDepartureTests` |
| endre kva ESP-en sender | `IngestRequest` (+ `IngestService`) og ein test. Hugs at firmwaren må endrast likt. |
| leggje til eit varsel | `DashboardService.overview` |
| lage ei ny admin-side | metode i `AdminController` + logikk i `AdminService` + mal i `templates/admin/` + lenkje i `fragments.html` |
| endre kven som får sjå kva | `SecurityConfig` (URL-ar) eller `WorksiteAccess` (per arbeidsplass), og ein test i `AccessTests` |
| endre utsjånad | `static/css/app.css` og malane |

---

## 14. Spørsmål til deg sjølv

Svar med eigne ord, gjerne i chatten, så kan vi sparre om svara.

1. Kvifor er `IngestController` berre tre linjer? Kva hadde vore problemet om logikken låg der?
2. I `Visit.seen()` blir det aldri kalla `save()`. Korleis blir endringa likevel lagra?
3. Kva skjer med ein formann som skriv `/site/2` i adressefeltet når han berre har tilgang til plass 1? Kva fil stoppar han?
4. Kvifor brukar koden `clock.instant()` og ikkje `Instant.now()`?
5. Ein arbeidar går ut i 14 minutt og kjem tilbake. Kvifor blir det framleis eitt besøk? Kva linje avgjer det?
6. Mottakaren mistar nettet i to timar. Kvifor blir ingen registrerte som dratt i mellomtida?
7. Kva er skilnaden på `V2__domain.sql` og `ddl-auto=validate`? Kven lagar tabellane?
8. Kvifor blir nøklane til mottakarane hasha med SHA-256, men passorda med bcrypt?
