package no.ezreg.ingest;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Her sender ESP32-mottakarane (og simulatoren) meldingane sine. */
@RestController
@RequestMapping("/api/v1")
public class IngestController {

    private final IngestService ingestService;

    public IngestController(IngestService ingestService) {
        this.ingestService = ingestService;
    }

    @PostMapping("/ingest")
    public IngestResponse ingest(@AuthenticationPrincipal ReceiverPrincipal receiver,
                                 @Valid @RequestBody IngestRequest request) {
        return ingestService.ingest(receiver.receiverId(), request);
    }
}
