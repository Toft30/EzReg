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
        Receiver r = new Receiver(worksites.findById(worksiteId).orElseThrow(), name);
        String key = ReceiverKeys.generate();
        r.setKeyHash(ReceiverKeys.hash(key));
        return new NewKey(receivers.save(r), key);
    }

    /** Lagar ny nøkkel. Den gamle sluttar å virke med ein gong. */
    @Transactional
    public String rotateKey(Long receiverId) {
        Receiver r = receivers.findById(receiverId).orElseThrow();
        String key = ReceiverKeys.generate();
        r.setKeyHash(ReceiverKeys.hash(key));
        return key;
    }

    @Transactional
    public void setEnabled(Long receiverId, boolean enabled) {
        receivers.findById(receiverId).orElseThrow().setEnabled(enabled);
    }

    @Transactional
    public void setMinRssi(Long receiverId, int minRssi) {
        receivers.findById(receiverId).orElseThrow().setMinRssi(minRssi);
    }
}
