package no.ezreg;

import no.ezreg.admin.AdminService;
import no.ezreg.receiver.ReceiverService;
import no.ezreg.site.Worksite;
import no.ezreg.user.AppUser;
import no.ezreg.worker.Beacon;
import no.ezreg.worker.Worker;
import org.springframework.stereotype.Component;

/** Lagar testdata gjennom dei same tenestene som admin-sidene brukar. */
@Component
class TestData {

    final AdminService admin;
    final ReceiverService receivers;

    TestData(AdminService admin, ReceiverService receivers) {
        this.admin = admin;
        this.receivers = receivers;
    }

    record Site(Worksite worksite, String receiverKey, Long receiverId) {}

    Site site(String name) {
        Worksite w = admin.createWorksite(name, null);
        var r = receivers.create(w.getId(), "Mottakar " + name);
        return new Site(w, r.key(), r.receiver().getId());
    }

    Worker workerWithBeacon(String name, int minor) {
        Worker w = admin.createWorker(name, "Firma AS", null);
        Beacon b = admin.createBeacon(1, minor, null);
        admin.assignBeacon(b.getId(), w.getId());
        return w;
    }

    AppUser foreman(String username, Worksite site) {
        AppUser u = admin.createForeman(username, username, "passord123");
        admin.addForeman(site.getId(), u.getId());
        return u;
    }
}
