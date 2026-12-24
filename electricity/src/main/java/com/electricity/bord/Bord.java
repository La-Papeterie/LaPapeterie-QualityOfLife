package com.electricity.bord;

import com.electricity.ElectricityMod;
import com.electricity.block.DeviceBlock;
import com.electricity.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Tout ce qui est relié sur un même bateau : commandes, moteurs, batteries et feux. À terre, les éléments proches forment aussi un bord. */
public final class Bord {
    private static int suite = 1;
    /** 1 tick = 1/72 000 h en temps réel, 1/1 000 h au temps du monde. */
    private static final double H_REEL = 1 / 72000.0, H_MONDE = 1 / 1000.0;
    /** Puissance qu'une batterie peut fournir (W). */
    public static final double DEBIT = 100_000;

    public final int numero = suite++;
    final ServerLevel level;
    long navire = Navire.AUCUN;
    final List<Piece> pieces = new ArrayList<>();
    private final List<CommandeEntity> commandes = new ArrayList<>();
    private final List<Moteur> moteurs = new ArrayList<>();
    private final List<BatterieEntity> batteries = new ArrayList<>();
    private final List<FeuEntity> feux = new ArrayList<>();
    private final List<FlotteurEntity> flotteurs = new ArrayList<>();
    private final List<PompeEntity> pompes = new ArrayList<>();
    private final Flottaison flottaison = new Flottaison();

    private boolean contact, allumeFeux, capTenu;
    private double gaz, barre, cible;
    private Vec3 ancre;
    private int corne;
    private boolean cran;

    private ServerPlayer pilote;
    private int touches, silence;
    /** Volant ou manette tenus à la main : l'autopilote et le retour au centre attendent. */
    private int tenu;

    private double wh, whMax, kw, kwMax, part = 1, cap;
    private Navire.Mesure mesure;
    private int ticks, vuGaz = -1, vuBarre = -1;

    Bord(ServerLevel level) { this.level = level; }

    // ---------------------------------------------------------------- sauvegarde, portée par chaque pièce

    CompoundTag etat() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("contact", contact);
        t.putBoolean("feux", allumeFeux);
        t.putDouble("gaz", gaz);
        t.putDouble("barre", barre);
        if (ancre != null) {
            t.putDouble("ax", ancre.x);
            t.putDouble("az", ancre.z);
        }
        flottaison.ecrit(t);
        return t;
    }

    void reprend(CompoundTag t) {
        contact = t.getBoolean("contact");
        allumeFeux = t.getBoolean("feux");
        gaz = Mth.clamp(t.getDouble("gaz"), -1, 1);
        barre = Mth.clamp(t.getDouble("barre"), -1, 1);
        flottaison.lit(t);
        ancre = t.contains("ax") ? new Vec3(t.getDouble("ax"), 0, t.getDouble("az")) : null;
    }

    void compose(List<Piece> p) {
        pieces.clear();
        pieces.addAll(p);
        commandes.clear();
        moteurs.clear();
        batteries.clear();
        feux.clear();
        flotteurs.clear();
        pompes.clear();
        for (Piece x : p) {
            if (x instanceof CommandeEntity c) commandes.add(c);
            else if (x instanceof Moteur m) moteurs.add(m);
            else if (x instanceof BatterieEntity b) batteries.add(b);
            else if (x instanceof FeuEntity f) feux.add(f);
            else if (x instanceof FlotteurEntity f) flotteurs.add(f);
            else if (x instanceof PompeEntity q) pompes.add(q);
            Piece.Lien l = x.lien();
            if (l.bord != this || l.numero != numero) {
                l.bord = this;
                l.numero = numero;
                x.montre();
            }
        }
        pompes.sort(java.util.Comparator.comparing(q -> q.getBlockPos()));
        commandes.sort(java.util.Comparator.comparing(c -> c.element()));
        if (!feux.isEmpty()) couleurs();
    }

    List<BatterieEntity> batteries() { return batteries; }

    /** Un vaisseau sans rien de notre bord que des feux ou des batteries garde sa physique d'origine. */
    boolean tient() { return !(commandes.isEmpty() && moteurs.isEmpty() && flotteurs.isEmpty() && pompes.isEmpty()); }

    /** Vers l'avant : là où regarde le pilote ; sans commande, à l'opposé des moteurs. */
    Direction avant() {
        if (!commandes.isEmpty()) return commandes.get(0).getBlockState().getValue(DeviceBlock.FACING).getOpposite();
        for (Moteur m : moteurs) if (!m.arbre()) return m.entite().getBlockState().getValue(DeviceBlock.FACING).getOpposite();
        return Direction.NORTH;
    }

    /** Rouge à bâbord, vert à tribord, blanc dans l'axe (mât et poupe). */
    private void couleurs() {
        double min = 1e9, max = -1e9;
        Direction d = avant().getClockWise();
        for (Piece p : pieces) {
            double x = cote(p.entite().getBlockPos(), d);
            min = Math.min(min, x);
            max = Math.max(max, x);
        }
        for (FeuEntity f : feux) {
            double x = cote(f.getBlockPos(), d) - (min + max) / 2;
            f.teinte(max - min < 1.5 || Math.abs(x) < 0.75 ? 0 : x < 0 ? 1 : 2);
        }
    }

    private static double cote(BlockPos p, Direction d) { return p.getX() * d.getStepX() + p.getZ() * d.getStepZ(); }

    // ---------------------------------------------------------------- à chaque tick

    void tick() {
        ticks++;
        mesure = Navire.mesure(level, navire);
        Vec3 av = Vec3.atLowerCornerOf(avant().getNormal());
        BlockPos ici = pieces.get(0).entite().getBlockPos();
        Vec3 avMonde = Navire.dirMonde(level, ici, av);
        cap = (Math.toDegrees(Math.atan2(avMonde.x, -avMonde.z)) + 360) % 360;
        pilotage();
        flottaison.tick(level, navire, mesure, flotteurs, pompes, wh > 1, ticks);
        energie();
        pousse(av);
        for (FeuEntity f : feux) f.allume(allumeFeux && wh > 1);
        if (corne > 0) corne--;
        int g = (int) Math.round(Math.abs(gaz) * 15), b = (int) Math.round(7.5 + barre * 7.5);
        if (g != vuGaz || b != vuBarre) {
            vuGaz = g;
            vuBarre = b;
            for (CommandeEntity c : commandes) level.updateNeighbourForOutputSignal(c.getBlockPos(), c.getBlockState().getBlock());
        }
        if (ticks % 2 == 0) envoie(ici);
    }

    /** Signal de comparateur : manette de 0 à 15, volant de 0 (bâbord) à 15 (tribord). Commande aussi les gouvernes et les paliers de Clockwork. */
    int signal(Element e) { return e == Element.GAZ ? Math.max(0, vuGaz) : e == Element.VOLANT ? Math.max(0, vuBarre) : 0; }

    private void pilotage() {
        double avance = 0, tourne = 0;
        if (pilote != null) {
            if (pilote.isRemoved() || pilote.isDeadOrDying() || ++silence > 40 || loin(pilote, 5)) lache();
            else {
                avance = (touches & 1) - (touches >> 1 & 1);
                tourne = (touches >> 3 & 1) - (touches >> 2 & 1);
            }
        }
        float[] s = Navire.siege(level, navire);
        if (s != null && pilote == null) {
            avance = s[0];
            tourne = -s[1];
        }
        // Cran du point mort : la manette s'y arrête, il faut relâcher la touche pour passer de l'autre côté.
        if (Math.abs(avance) < 0.01) cran = false;
        else if (!cran) {
            double avant = gaz;
            gaz = Mth.clamp(gaz + avance * 0.025, -1, 1);
            if (avant != 0 && (Math.abs(gaz) < 0.0125 || avant > 0 != gaz > 0)) {
                gaz = 0;
                cran = true;
            }
        }
        if (tenu > 0) {
            tenu--;
            return;
        }
        if (Math.abs(tourne) > 0.01) {
            capTenu = false;
            barre = Mth.clamp(barre + tourne * 0.07, -1, 1);
        } else if (capTenu && mesure != null) {
            double ecart = Mth.wrapDegrees(cible - cap);
            // Le lacet est positif vers bâbord : il freine un virage à tribord.
            double voulue = Mth.clamp(ecart * 0.035 + mesure.lacet() * 1.6, -1, 1);
            barre += Mth.clamp(voulue - barre, -0.06, 0.06);
        } else if (pilote != null || s != null || mesure != null && mesure.vitesse().horizontalDistance() > 1) barre += Mth.clamp(-barre, -0.05, 0.05);
    }

    private void energie() {
        wh = whMax = 0;
        double debit = 0;
        for (BatterieEntity b : batteries) {
            wh += b.wh();
            whMax += BatterieEntity.CAPACITE;
            if (b.wh() > 1) debit += DEBIT;
        }
        double demande = 0, monde = 0;
        boolean marche = contact && ancre == null && wh > 1;
        for (Moteur m : moteurs) {
            double vise = !marche ? 0 : m.arbre() ? gaz * Math.min(1, part) : gaz, r = m.regime();
            m.regime(Math.abs(vise - r) < 0.035 ? vise : r + Math.signum(vise - r) * 0.035);
            demande += m.watts();
            monde += m.wattsMonde();
        }
        double bord = (allumeFeux ? 12 * feux.size() : 0) + (contact ? 60 : 0) + flottaison.watts();
        kwMax = debit / 1000;
        part = demande <= debit ? 1 : debit / demande;
        kw = (demande * part + bord) / 1000;
        tire((demande * part + bord) * H_REEL + monde * H_MONDE);
    }

    /** Vide les batteries en même temps, chacune selon ce qui lui reste. */
    private void tire(double besoin) {
        if (besoin <= 0 || wh <= 0) return;
        double k = Math.min(1, besoin / wh);
        for (BatterieEntity b : batteries) b.wh(b.wh() * (1 - k));
    }

    private void pousse(Vec3 av) {
        if (mesure == null) return;
        List<Navire.Helice> h = new ArrayList<>();
        double vmax = 0;
        for (Moteur m : moteurs) if (m instanceof HorsBordEntity x) {
            vmax = Math.max(vmax, x.reglage().vmax() / 3.6);
            x.plonge(level, barre);
            if (x.dansEau() && Math.abs(x.regime()) > 0.01) h.add(new Navire.Helice(x.helice(), x.direction(barre), x.reglage().watts() * part, x.reglage().vmax() / 3.6, x.regime()));
        }
        if (ancre != null && mesure.position().subtract(ancre.x, mesure.position().y, ancre.z).horizontalDistance() > 64) ancre = null; // bateau déplacé par une commande
        double houle = 0.5 + 1.6 * level.getRainLevel(1) + 2.2 * level.getThunderLevel(1);
        if (!tient()) return;
        Navire.publie(new Navire.Pousse(navire, Navire.dimension(level), System.nanoTime(), List.copyOf(h), av, barre, vmax, contact, ancre, houle, mesure.masse(), flottaison.flot(), flottaison.pret()));
    }

    private double kmh() {
        if (mesure == null) return 0;
        double a = Math.toRadians(cap);
        return 3.6 * (mesure.vitesse().x * Math.sin(a) - mesure.vitesse().z * Math.cos(a));
    }

    // ---------------------------------------------------------------- joueurs

    private Vec3 centre(BlockPos p) { return Navire.monde(level, p, Vec3.atCenterOf(p)); }

    private boolean loin(ServerPlayer p, double r) {
        for (CommandeEntity c : commandes) if (c.element() == Element.VOLANT && centre(c.getBlockPos()).distanceTo(p.getEyePosition()) < r) return false;
        return true;
    }

    private void envoie(BlockPos ici) {
        Vec3 c = centre(ici);
        CompoundTag t = null;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(c) > 96 * 96) continue;
            if (t == null) t = vue();
            Net.toPlayer(p, "bord", t);
        }
    }

    private CompoundTag vue() {
        CompoundTag t = new CompoundTag();
        t.putInt("n", numero);
        t.putInt("drapeaux", (contact ? 1 : 0) | (allumeFeux ? 2 : 0) | (corne > 0 ? 4 : 0) | (ancre != null ? 8 : 0) | (capTenu ? 16 : 0) | (navire != Navire.AUCUN ? 32 : 0) | (wh > 1 ? 64 : 0));
        t.putFloat("gaz", (float) gaz);
        t.putFloat("barre", (float) barre);
        t.putFloat("wh", (float) wh);
        t.putFloat("whMax", (float) whMax);
        t.putFloat("kw", (float) kw);
        t.putFloat("kwMax", (float) kwMax);
        t.putFloat("part", (float) part);
        t.putFloat("kmh", (float) kmh());
        t.putFloat("cap", (float) cap);
        t.putFloat("cible", (float) cible);
        t.putLong("navire", navire);
        t.putInt("pilote", pilote == null ? -1 : pilote.getId());
        ListTag l = new ListTag();
        for (Moteur m : moteurs) {
            CompoundTag x = new CompoundTag();
            x.putLong("p", m.entite().getBlockPos().asLong());
            m.reglage().ecrit(x);
            x.putFloat("r", (float) m.regime());
            x.putBoolean("arbre", m.arbre());
            x.putBoolean("eau", m instanceof HorsBordEntity h && h.dansEau());
            l.add(x);
        }
        t.put("moteurs", l);
        t.put("flot", flottaison.vue(wh > 1));
        return t;
    }

    private void lache() {
        pilote = null;
        touches = 0;
    }

    static void dit(ServerPlayer p, String s, ChatFormatting c) { p.displayClientMessage(Component.literal(s).withStyle(c), true); }

    private void son(BlockPos p, net.minecraft.sounds.SoundEvent s, float v, float ton) {
        Vec3 c = centre(p);
        level.playSound(null, c.x, c.y, c.z, s, SoundSource.BLOCKS, v, ton);
    }

    /** Demande d'un joueur, déjà vérifiée : la commande existe et elle est à portée. */
    void commande(ServerPlayer p, CommandeEntity c, CompoundTag t) {
        switch (t.getString("op")) {
            case "gaz" -> {
                if (c.element() != Element.GAZ || Float.isNaN(t.getFloat("v"))) return;
                double avant = gaz;
                gaz = Mth.clamp(t.getFloat("v"), -1, 1);
                if ((avant == 0) != (gaz == 0)) son(c.getBlockPos(), ElectricityMod.CLICK, 0.35F, 0.7F);
                if (!contact && gaz != 0 && avant == 0) dit(p, "Moteurs coupés : appuie sur Contact à la console", ChatFormatting.GOLD);
            }
            case "barre" -> {
                if (c.element() != Element.VOLANT || Float.isNaN(t.getFloat("v"))) return;
                barre = Mth.clamp(t.getFloat("v"), -1, 1);
                capTenu = false;
                tenu = 10;
            }
            case "pilote" -> {
                if (c.element() != Element.VOLANT) return;
                if (!t.getBoolean("on")) {
                    if (pilote == p) lache();
                } else if (pilote != null && pilote != p) dit(p, pilote.getGameProfile().getName() + " tient déjà la barre", ChatFormatting.GOLD);
                else {
                    pilote = p;
                    touches = t.getInt("k");
                    silence = 0;
                }
            }
            case "bouton" -> {
                int i = t.getInt("b");
                if (c.element() == Element.CONSOLE && i >= 0 && i < Element.Bouton.values().length) bouton(p, c, Element.Bouton.values()[i]);
            }
            default -> {}
        }
        for (Piece x : pieces) x.entite().setChanged();
    }

    /** Réglage de la flottaison, depuis l'écran, un flotteur ou une pompe. */
    void flottaison(net.minecraft.world.level.block.entity.BlockEntity depuis, CompoundTag t) {
        if (depuis instanceof FlotteurEntity f) f.regle(t);
        flottaison.regle(t);
        for (Piece x : pieces) x.entite().setChanged();
    }

    private void bouton(ServerPlayer p, CommandeEntity c, Element.Bouton b) {
        if (b != Element.Bouton.CORNE) son(c.getBlockPos(), ElectricityMod.CLICK, 0.5F, 1.1F);
        switch (b) {
            case CONTACT -> {
                if (!contact && wh <= 1) {
                    dit(p, batteries.isEmpty() ? "Aucune batterie à bord" : "Batteries vides", ChatFormatting.RED);
                    return;
                }
                contact = !contact;
                if (contact && Math.abs(gaz) > 0.01) {
                    // Comme sur un vrai bateau : on ne démarre qu'au point mort.
                    contact = false;
                    dit(p, "Remets d'abord la manette au point mort", ChatFormatting.GOLD);
                } else {
                    son(c.getBlockPos(), contact ? ElectricityMod.CONTACT_ON : ElectricityMod.CONTACT_OFF, 0.7F, 1);
                    dit(p, contact ? moteurs.isEmpty() ? "Tableau allumé, aucun moteur à bord" : moteurs.size() + (moteurs.size() > 1 ? " moteurs prêts" : " moteur prêt") : "Moteurs coupés", ChatFormatting.WHITE);
                }
            }
            case FEUX -> {
                allumeFeux = !allumeFeux;
                if (feux.isEmpty()) dit(p, "Aucun feu de navigation à bord", ChatFormatting.GOLD);
            }
            case CORNE -> {
                if (corne > 0) return;
                corne = 24;
                son(c.getBlockPos(), ElectricityMod.CORNE, 3, 1);
            }
            case ANCRE -> {
                if (mesure == null) dit(p, "Le bateau n'est pas à l'eau", ChatFormatting.GOLD);
                else if (ancre != null) {
                    ancre = null;
                    dit(p, "Ancre levée", ChatFormatting.WHITE);
                } else if (mesure.vitesse().horizontalDistance() > 4) dit(p, "Trop vite pour mouiller l'ancre", ChatFormatting.GOLD);
                else {
                    ancre = new Vec3(mesure.position().x, 0, mesure.position().z);
                    dit(p, "Ancre mouillée", ChatFormatting.WHITE);
                }
                if (mesure != null) son(c.getBlockPos(), net.minecraft.sounds.SoundEvents.CHAIN_PLACE, 1, 0.6F);
            }
            case CAP -> {
                if (mesure == null) {
                    dit(p, "Le bateau n'est pas à l'eau", ChatFormatting.GOLD);
                    return;
                }
                capTenu = !capTenu;
                cible = cap;
                dit(p, capTenu ? "Cap tenu : " + Math.round(cap) + "°" : "Autopilote coupé", ChatFormatting.WHITE);
            }
            case QUILLE -> quille(p, c);
        }
    }

    /** Met la coque à l'eau, ou la repose dans le monde. */
    private void quille(ServerPlayer p, CommandeEntity c) {
        if (!Navire.VS) {
            dit(p, "Il faut Valkyrien Skies pour naviguer", ChatFormatting.RED);
            return;
        }
        gaz = 0;
        contact = false;
        BlockPos pos = c.getBlockPos();
        if (mesure == null) {
            int n = Navire.assemble(level, pos);
            dit(p, n < 0 ? "Coque trop grande (plus de " + -n + " blocs) : elle touche sans doute un quai" : "Bateau à l'eau : " + n + " blocs", n < 0 ? ChatFormatting.RED : ChatFormatting.GREEN);
        } else {
            ancre = null;
            if (!Navire.EUREKA) dit(p, "Il faut Eureka pour remettre le bateau à sec", ChatFormatting.RED);
            else if (Navire.demonte(level, navire, pos)) dit(p, "Bateau remis en place", ChatFormatting.GREEN);
            else dit(p, "Arrête et stabilise d'abord le bateau", ChatFormatting.GOLD);
        }
        Flotte.de(level).presse();
    }
}
