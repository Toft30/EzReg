package no.ezreg.ingest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import no.ezreg.receiver.PowerSource;

/** Meldinga ESP32 sender til POST /api/v1/ingest. Sjå PLAN.md, punkt 1. */
public record IngestRequest(
        @NotNull @PositiveOrZero Long seq,
        @NotNull Instant sentAt,
        @Valid DeviceStatus device,
        @Valid @Size(max = 500) List<Sighting> sightings) {

    public record DeviceStatus(
            Integer batteryMv,
            @Min(0) @Max(100) Integer batteryPct,
            PowerSource power,
            Integer rssiLte,
            @Size(max = 40) String fw) {
    }

    public record Sighting(
            @NotNull @Min(0) @Max(65535) Integer major,
            @NotNull @Min(0) @Max(65535) Integer minor,
            Integer rssi,
            @NotNull Instant firstSeen,
            @NotNull Instant lastSeen,
            @Min(0) @Max(100) Integer beaconBatteryPct) {
    }

    public List<Sighting> sightingsOrEmpty() {
        return sightings == null ? List.of() : sightings;
    }
}
