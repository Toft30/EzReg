package no.ezreg.dashboard;

/** level: "error" (raud), "warn" (gul) eller "info". */
public record Alert(String level, String text) {
}
