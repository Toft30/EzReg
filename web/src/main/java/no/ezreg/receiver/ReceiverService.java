package no.ezreg.receiver;

import no.ezreg.site.WorksiteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceiverService {

    public record NewKey(Receiver receiver, String key) {}

    private final ReceiverRepository receivers;
    private final WorksiteRepository worksites;

    public ReceiverService(ReceiverRepository receivers, WorksiteRepository worksites) {
        this.receivers = receivers;
        this.worksites = worksites;
    }

    /** Lagar ein mottakar med ny nøkkel. Nøkkelen i klartekst blir berre returnert her. */
    @Transactional
    public NewKey create(Long worksiteId, String name) {
        if (name == null || name.isBlank()){
            throw new IllegalArgumentException("Mottakaren må ha eit namn.");
        }
        var site = worksites.findById(worksiteId).orElseThrow(() -> new IllegalArgumentException("Fann ikkje arbeidsplassen."));
        
        Receiver r = new Receiver(site, name.trim());
        String key = ReceiverKeys.generate();
        r.setKeyHash(ReceiverKeys.hash(key));

        return new NewKey(receivers.save(r), key);
    }

    /** Lagar ny nøkkel. Den gamle sluttar å virke med ein gong. */
    @Transactional
    public String rotateKey(Long receiverId) {
        Receiver r = receivers.findById(receiverId).orElseThrow(() -> new IllegalArgumentException("Fann ikkje mottakaren."));
        String key = ReceiverKeys.generate();
        r.setKeyHash(ReceiverKeys.hash(key));
        return key;
    }

    @Transactional
    public void setEnabled(Long receiverId, boolean enabled) {
        receivers.findById(receiverId).orElseThrow(() -> new IllegalArgumentException("Fann ikkje mottakaren.")).setEnabled(enabled);
    }

    @Transactional
    public void setMinRssi(Long receiverId, int minRssi) {
        if (minRssi < -120 || minRssi > 0){
            throw new IllegalArgumentException("Minste signalstyrke må vere i mellom -120 og 0.");
        }
        receivers.findById(receiverId).orElseThrow(() -> new IllegalArgumentException("Fann ikkje mottakaren.")).setMinRssi(minRssi);
    }
}
