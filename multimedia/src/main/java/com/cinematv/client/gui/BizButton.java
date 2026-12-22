package com.cinematv.client.gui;

import com.minephone.client.ClientBiz;
import net.minecraft.client.gui.components.Button;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Bouton qui fait défiler les entreprises MineBusiness du joueur (et « compte du gérant »). */
final class BizButton {
    static Button create(int x, int y, int w, String label, Supplier<String> get, Consumer<String> set) {
        if (!ClientBiz.loaded) ClientBiz.request();
        return Button.builder(Component.literal(label + name(get.get())), b -> {
            List<CompoundTag> l = ClientBiz.mine;
            int i = -1;
            for (int k = 0; k < l.size(); k++) if (l.get(k).getString("id").equals(get.get())) i = k;
            set.accept(++i >= l.size() ? "" : l.get(i).getString("id"));
            b.setMessage(Component.literal(label + name(get.get())));
        }).bounds(x, y, w, 20).build();
    }

    static String name(String id) {
        if (id.isEmpty()) return "compte du gérant";
        CompoundTag b = ClientBiz.find(id);
        return b == null ? "entreprise reliée" : b.getString("name");
    }

    private BizButton() {}
}
