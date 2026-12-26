package com.minephone.client.pc;

import com.minephone.client.Gps;

/** Fenêtre du Store. */
public final class StoreWin extends PlancheWin {
    public StoreWin(ComputerScreen pc) {
        super("Store", "store", new Store(new Store.Poste() {
            @Override public boolean installee(String id) { return PcApps.installee(pc.set, id); }

            @Override
            public void installe(String id, boolean oui) {
                PcApps.installe(pc.set, id, oui);
                pc.save();
            }

            @Override public void ouvre(String id) { pc.openApp(id); }
            @Override public boolean enLigne() { return pc.online; }
            @Override public boolean admin() { return Gps.admin; }
        }));
    }
}
