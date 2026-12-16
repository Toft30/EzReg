package no.ezreg.ingest;

import java.time.Instant;

/** serverTime lèt ESP-en stille klokka si. */
public record IngestResponse(Instant serverTime, int accepted, int ignored, boolean duplicate) {
}
