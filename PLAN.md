# EzReg – plan for nettside og backend

Vala vi har gjort:

- **Språk og rammeverk:** Java 21 og Spring Boot. Du har JDK 22, og det kan byggje Java 21-kode.
- **Byggjeverktøy:** Maven med Maven Wrapper (`mvnw`), så ingen treng å installere Maven.
- **Nettside:** Thymeleaf, der Spring lagar HTML-sidene på serveren. Litt htmx oppdaterer sida automatisk.
- **Database:** PostgreSQL i Docker når vi utviklar, og PostgreSQL i EU/EØS i drift. Flyway held styr på tabellane.

Kjeldekoden skal liggje i `web/`. Seinare kan `firmware/` (ESP32) få plass ved sida av.

---

## 1. Meldinga frå ESP32 til serveren

- Mottakaren sender `POST https://<server>/api/v1/ingest` med `Authorization: Bearer <nøkkel>`.
- **Kvar mottakar har sin eigen nøkkel.** Nøkkelen blir laga i admin-sida og vist berre éin gong. I databasen ligg berre ein SHA-256-hash av han. Ein nøkkel som kjem på avvegar, kan sperrast utan at dei andre mottakarane blir råka.
- ESP-en samlar opp det han ser og sender **éi melding kvart minutt**. Han sender sjølv om han ikkje har sett nokon beacon, og då fungerer meldinga som «eg lever» (heartbeat).
- Får ESP-en ikkje sendt, tek han vare på meldingane og sender dei når nettet er tilbake. Difor har meldinga både tidsstempel og løpenummer.

```json
{
  "seq": 18234,
  "sentAt": "2026-12-16T07:31:00Z",
  "device": { "batteryMv": 3870, "batteryPct": 72, "power": "BATTERY", "rssiLte": -95, "fw": "0.1.0" },
  "sightings": [
    { "major": 1, "minor": 1042, "rssi": -68, "firstSeen": "2026-12-16T07:30:04Z",
      "lastSeen": "2026-12-16T07:30:58Z", "beaconBatteryPct": 85 }
  ]
}
```

- Serveren kjenner alt den faste UUID-en vår. ESP-en filtrerer på han, så UUID-en blir ikkje send. Det sparar data over LTE-M.
- `beaconBatteryPct` kan mangle. iBeacon-pakka har ikkje med batteri, så vi må sjekke om FeasyBeacon kan sende batterinivået i ein eigen pakke (sjå opne spørsmål).
- Serveren svarar `200 {"serverTime": "..."}`, slik at ESP-en kan stille klokka si. Får serveren same `seq` to gonger, blir den andre meldinga ignorert.

## 2. Datamodell

| Tabell | Innhald |
|---|---|
| `worksite` (arbeidsplass) | namn, adresse, `active`, `ended_at`. Datoen i `ended_at` styrer slettinga etter 6 månader. |
| `app_user` | brukarnamn, passord-hash, rolle (`ADMIN` eller `FOREMAN`) |
| `worksite_foreman` | kva formann høyrer til kva arbeidsplass |
| `worker` (arbeidar) | namn, firma, ev. telefon. Berre det formannen faktisk treng (dataminimering). |
| `beacon` | `major`, `minor` (unik), sist sett, sist kjende batterinivå |
| `beacon_assignment` | arbeidar ↔ beacon med `valid_from`/`valid_to`. Når ein beacon får ny eigar, stemmer historikken framleis. |
| `receiver` (mottakar) | arbeidsplass, namn, nøkkel-hash, sist høyrt frå, batteri, straumkjelde, minste RSSI |
| `visit` (registrering) | arbeidar, arbeidsplass, `arrived_at`, `last_seen_at`, `left_at` (tom så lenge personen er på plassen) |

Kvar enkelt observasjon blir **ikkje** lagra for alltid. Kvar melding oppdaterer berre `last_seen_at` på det opne besøket. Då lagrar vi minst mogleg, slik GDPR krev.

## 3. Innlogging og tilgang

- Spring Security med innlogging via skjema og økter (sessions). Passorda blir hasha med **bcrypt**, som følgjer med Spring, så vi treng ingen ekstra bibliotek. Vi kan byte til argon2 seinare.
- Det finst to roller:
  - `ADMIN` (de to) legg inn arbeidsplassar, formenn, arbeidarar, beaconar og mottakarar.
  - `FOREMAN` ser **berre** dei arbeidsplassane han er knytt til.
- Tilgangen blir sjekka i tenestelaget, ikkje berre i menyen. Alle oppslag går gjennom `worksiteId` + innlogga brukar, og eigne testar skal prøve å opne ein annan arbeidsplass.
- Webdelen (innlogging, CSRF) og API-et `/api/v1/ingest` (nøkkel, utan økt) har kvar sitt sett med tryggingsreglar.

## 4. Oversikta til formannen

- **På plass no:** namn, firma, når personen kom og kor lenge hen har vore der. Sida oppdaterer seg sjølv kvart 30. sekund.
- **Historikk:** vel ein dato eller ein periode og sjå kom, dro og varigheit. Lista kan lastast ned som CSV.
- **Varsel** som vist øvst på sida:
  - Lite batteri på ein beacon (under 20 %).
  - Lite batteri på ESP-en, eller at han går på batteri fordi straumen er borte.
  - Mottakaren er fråkopla fordi serveren ikkje har høyrt frå han på 5 minutt.
- E-post- eller SMS-varsel kan vi leggje til seinare.

## 5. Når nokon har dratt

- Ein jobb køyrer kvart minutt.
- Eit opent besøk blir lukka når **mottakaren har vore i live i 15 minutt etter at beaconen sist vart sett**, utan å sjå han att. Formelen er `receiver.last_heard - visit.last_seen_at >= 15 min`.
- Då blir `left_at` sett til `last_seen_at`, altså tidspunktet personen sist vart sett.
- **Er mottakaren fråkopla, blir ingen registrerte som dratt.** Regelen over sørgjer for det av seg sjølv: utan nye meldingar veks ikkje `last_heard`. Når mottakaren kjem tilbake, sender han dei lagra meldingane, og regelen blir rett av seg sjølv.
- Kjem ein beacon tilbake innan 15 minutt, held det same besøket fram (til dømes etter ein tur til bilen).
- Vi kan setje ein minste RSSI per mottakar, slik at folk som går forbi utanfor gjerdet, ikkje blir registrerte.
- Dette blir testa med einingstestar som har fast klokke.

## 6. Simulator

- Simulatoren er ei side i appen som berre er aktiv i `dev`-profilen. Ho sender **ekte HTTP-kall** til `/api/v1/ingest` med nøkkelen til ein mottakar. Då testar vi heile vegen, også nøkkelsjekken.
- Med knappar kan du:
  - la arbeidar X kome eller gå
  - setje batteriet på beacon eller ESP lågt
  - «dra ut kabelen», altså stoppe heartbeat
  - spole fram i tid
- Ferdige scenario: «vanleg arbeidsdag», «tur til bilen i 10 min» og «mottakar fråkopla i 30 min».

## 7. Drift og hosting

- `docker-compose.yml` i `web/` startar Postgres når vi utviklar. Testane brukar Testcontainers.
- I drift trengst ein VPS hos ein leverandør med datasenter i EU/EØS, gjerne europeisk eigd. Døme er Hetzner (DE/FI) eller UpCloud (FI). Appen og Postgres køyrer i Docker, og Caddy ordnar HTTPS automatisk.
- Vi tek dagleg sikkerheitskopi av databasen, og han blir lagra i EU.
- Ein nattleg jobb slettar data for arbeidsplassar der `ended_at` er meir enn 6 månader tilbake.
- Alle tider blir lagra i UTC og viste i `Europe/Oslo`.

---

## Stegvis arbeidsplan

| Steg | Kva | Ferdig når | Status |
|---|---|---|---|
| 0 | **Skjelett:** Maven-prosjekt i `web/`, Postgres i Docker, Flyway, startside | `./mvnw spring-boot:run` viser ei side | ✅ |
| 1 | Datamodell, migrasjonar og admin-sider for å leggje inn data | Admin kan registrere arbeidsplass, arbeidar, beacon og mottakar | ✅ |
| 2 | Innlogging og roller | Formann A ser ikkje arbeidsplassen til formann B (testa) | ✅ |
| 3 | Ingest-API og «kom»-registrering | Ein `curl`-kommando med nøkkel lagar eit besøk | ✅ |
| 4 | «Dro»-regelen med testar | Testane for 15-minuttsregelen og fråkopling er grøne | ✅ |
| 5 | Simulator | Heile dagen kan spelast av utan maskinvare | ✅ |
| 6 | Oversikt for formannen, historikk og varsel | Formannen ser kven som er der og kor lenge | ✅ |
| 7 | GDPR-delar: sletting etter 6 mnd, innsyn eller eksport per arbeidar | Ein jobb slettar gamle data | ✅ |
| 8 | Hosting i EU/EØS med HTTPS | Sida er oppe på eige domene | ⏳ |
| 9 | ESP32-firmware mot same API | Ein ekte beacon gir ei registrering | ⏳ |

## Opne spørsmål

1. Kan FeasyBeacon-modellen de har, sende batterinivået sitt (t.d. Eddystone-TLM eller ein eigen Feasy-pakke ved sida av iBeacon)?
2. Kan ein formann ha fleire arbeidsplassar samstundes? Planen opnar for det.
3. Skal formannen sjølv kunne leggje inn arbeidarar og knyte dei til beaconar, eller skal berre de som admin gjere det?
