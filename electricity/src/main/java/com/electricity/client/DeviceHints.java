package com.electricity.client;

import com.electricity.ElectricityMod;
import com.electricity.block.BatteryBlock;
import com.electricity.block.CableBlock;
import com.electricity.block.ElectricFurnaceBlock;
import com.electricity.block.LampBlockEntity;
import com.electricity.block.OutletBlockEntity;
import com.electricity.block.PanelBlock;
import com.electricity.block.PylonBlock;
import com.electricity.block.PylonBlockEntity;
import com.electricity.block.ShutterBlock;
import com.electricity.block.ShutterBlockEntity;
import com.electricity.block.ShutterSwitchBlock;
import com.electricity.block.ShutterSwitchBlockEntity;
import com.electricity.block.SwitchBlock;
import com.electricity.block.SwitchBlockEntity;
import com.electricity.compat.Furniture;
import com.electricity.grid.GridBlock;
import com.electricity.grid.Solver;
import com.electricity.item.Bulb;
import com.electricity.item.BulbItem;
import com.electricity.item.LineItem;
import com.electricity.item.ToolCaseItem;
import fr.lapapeterie.qualityoflife.client.Visee;
import fr.lapapeterie.qualityoflife.client.Visee.Cible;
import fr.lapapeterie.qualityoflife.client.Visee.Vue;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Texte du viseur pour le réseau électrique : ce que font les outils et les clics. À inscrire avant les autres : la mallette passe devant les appareils. */
final class DeviceHints {
    private DeviceHints() {}

    static void init() { Visee.ajoute(v -> Cible.de(text(v))); }

    private static String text(Vue v) {
        BlockPos pos = Furniture.master(v.monde(), v.pos()), volet = ShutterBlock.master(v.monde(), pos);
        if (volet != null) pos = volet;
        BlockState s = v.monde().getBlockState(pos);
        var be = v.monde().getBlockEntity(pos);
        ItemStack held = v.main();
        BlockPos pylon = held.is(ElectricityMod.LINE) ? PylonBlock.base(v.monde(), pos) : null;
        if (pylon != null) return line(v, held, pylon);
        if (com.electricity.block.Encastre.ready(v.joueur())) {
            boolean seen = s.getBlock() instanceof CableBlock && !s.getValue(CableBlock.COVERED);
            if (v.joueur().isShiftKeyDown()) return seen ? "Rendre le câble invisible" : "Câble invisible, devant";
            return seen ? null : s.getBlock() instanceof CableBlock ? "Câble déjà dans ce bloc" : CableBlock.looks(s) ? "Passer le câble dans ce bloc" : null;
        }
        if (held.is(ElectricityMod.MULTIMETER)) return s.getBlock() instanceof GridBlock || Furniture.appliance(be) ? "Mesurer" : null;
        if (held.is(ElectricityMod.TOOL_CASE)) return tool(v, held, pos, s, be);
        if (be instanceof LampBlockEntity lamp) return lamp(v, lamp, held);
        if (be instanceof SwitchBlockEntity sw) {
            var links = sw.links[((SwitchBlock) s.getBlock()).key(s, pos, v.point().getLocation())];
            if (links.isEmpty()) return "Aucune lampe reliée : utilise la mallette";
            for (long l : links) if (v.monde().getBlockEntity(BlockPos.of(l)) instanceof LampBlockEntity o && o.on) return "Éteindre";
            return "Allumer";
        }
        if (be instanceof ShutterSwitchBlockEntity sw) {
            if (sw.links.isEmpty()) return "Aucun volet relié : utilise la mallette";
            for (long l : sw.links) if (v.monde().getBlockEntity(BlockPos.of(l)) instanceof ShutterBlockEntity o && o.moving()) return "Arrêter le volet";
            return ShutterSwitchBlock.up(pos, v.point()) ? "Monter le volet" : "Descendre le volet";
        }
        if (be instanceof ShutterBlockEntity o) return o.powered() ? "Volet : " + Math.round(100 * o.open(0)) + " % ouvert" : !held.isEmpty() ? null : o.moving() ? "Arrêter la manivelle" : "Manivelle (pas de courant)";
        if (com.electricity.eau.Eau.LIQUIDS && s.is(com.electricity.eau.Eau.COMPTEUR)) return eau(be, held);
        if (be instanceof OutletBlockEntity o && o.connectable() && held.isEmpty()) return !o.live ? "Prise sans courant" : o.on ? "Couper la prise" : "Mettre la prise en marche";
        if (be instanceof OutletBlockEntity o) return o.live ? "Prise sous tension" : "Prise sans courant";
        if (s.getBlock() instanceof CableBlock) return !s.getValue(CableBlock.COVERED) && held.getItem() instanceof BlockItem i && CableBlock.looks(i.getBlock().defaultBlockState()) ? "Cacher le câble" : null;
        if (s.getBlock() instanceof PanelBlock) return s.is(ElectricityMod.POSTE) ? "Ouvrir le poste" : s.is(ElectricityMod.TGBT) ? "Ouvrir le tableau général" : "Ouvrir le tableau";
        if (s.getBlock() instanceof ElectricFurnaceBlock) return "Ouvrir le four";
        return s.getBlock() instanceof BatteryBlock ? "Voir la charge" : null;
    }

    /** À part : ces classes n'existent qu'avec Liquids+. */
    private static String eau(net.minecraft.world.level.block.entity.BlockEntity be, ItemStack held) {
        if (!(be instanceof com.electricity.eau.CompteurEauEntity c)) return null;
        String l = String.format("%,.0f L", c.litres);
        return switch (c.raison) {
            case "reseau" -> l + " · coupé par le service des eaux";
            case "limite" -> l + " · limite atteinte";
            case "vanne" -> held.isEmpty() ? l + " · ouvrir la vanne" : l + " · vanne fermée";
            default -> l + (c.debit > 0 ? String.format(" · %.0f L/min", c.debit) : "") + (held.isEmpty() ? " · fermer la vanne" : "");
        };
    }

    private static String lamp(Vue v, LampBlockEntity lamp, ItemStack held) {
        int n = lamp.bulbs();
        if (held.getItem() instanceof BulbItem b && !lamp.style().strip()) {
            if (lamp.bulb == b.bulb) return "Cette ampoule est déjà en place";
            if (!v.joueur().getAbilities().instabuild && held.getCount() < n) return "Il faut " + n + " ampoules";
            return (lamp.bulb == Bulb.NONE ? "Placer " : "Changer ") + (n > 1 ? "les " + n + " ampoules" : "l'ampoule");
        }
        if (lamp.bulb == Bulb.NONE) return n > 1 ? "Il manque " + n + " ampoules" : "Il manque une ampoule";
        if (!held.isEmpty()) return null;
        if (lamp.style().plugged() && !v.joueur().isShiftKeyDown()) return lamp.volts < Solver.MIN_VOLTS ? lamp.outlet == 0 ? "À brancher sur une prise" : "Pas de courant" : lamp.on ? "Éteindre" : "Allumer";
        return lamp.volts < Solver.MIN_VOLTS ? "Régler la lampe (pas de courant)" : "Régler la lampe";
    }

    private static String tool(Vue v, ItemStack held, BlockPos pos, BlockState s, net.minecraft.world.level.block.entity.BlockEntity be) {
        if (be instanceof SwitchBlockEntity) return "Choisir cet interrupteur";
        if (be instanceof OutletBlockEntity) return "Choisir cette prise";
        if (be instanceof ShutterSwitchBlockEntity) return "Choisir ce bouton";
        BlockPos sel = ToolCaseItem.selected(held);
        var from = sel == null ? null : v.monde().getBlockEntity(sel);
        if (be instanceof ShutterBlockEntity sh) return !(from instanceof ShutterSwitchBlockEntity sw) ? "Choisis d'abord un bouton de volet" : sh.run().stream().anyMatch(o -> sw.links.contains(o.getBlockPos().asLong())) ? "Délier du bouton" : "Relier au bouton";
        if (be instanceof LampBlockEntity lamp) {
            if (from instanceof SwitchBlockEntity sw) return sw.links[ToolCaseItem.key(held)].contains(pos.asLong()) ? "Délier de l'interrupteur" : "Relier à l'interrupteur";
            if (from instanceof OutletBlockEntity) return !lamp.style().plugged() ? "Se câble, ne se branche pas" : lamp.outlet == sel.asLong() ? "Débrancher" : "Brancher";
            return "Choisis d'abord un interrupteur" + (lamp.style().plugged() ? " ou une prise" : "");
        }
        if (Furniture.appliance(be)) return !(from instanceof OutletBlockEntity) ? "Choisis d'abord une prise" : Furniture.pluggedAt(be, sel) ? "Débrancher" : "Brancher";
        return s.getBlock() instanceof CableBlock && s.getValue(CableBlock.COVERED) ? "Dévoiler le câble" : null;
    }

    private static String line(Vue v, ItemStack held, BlockPos to) {
        BlockPos from = LineItem.from(held);
        if (from == null) return "Partir de ce pylône";
        if (from.equals(to)) return "Annuler la ligne";
        if (v.monde().getBlockEntity(to) instanceof PylonBlockEntity e && Arrays.stream(e.lines).anyMatch(l -> l == from.asLong())) return "Retirer la ligne";
        int d = (int) Math.round(Math.sqrt(from.distSqr(to)));
        return from.closerThan(to, LineItem.REACH) ? "Tendre la ligne · " + d + " m" : "Trop loin : " + d + " m";
    }
}
