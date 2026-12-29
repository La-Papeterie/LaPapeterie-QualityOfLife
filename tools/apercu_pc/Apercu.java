import com.minephone.client.Roads;
import com.minephone.client.pc.GpsStudio;
import com.minephone.client.pc.Planche;
import com.minephone.quetes.Mission;
import fr.lapapeterie.qualityoflife.client.menu.ui.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.nbt.*;

/**
 * Dessine les logiciels de l'ordinateur hors du jeu, avec leur vrai code, et joue des clics.
 * Usage : apercu.sh dossier LxH [scénario…] ; un scénario = nom=page:x,y;x,y… (clics en pixels, « d » devant pour un clic droit).
 */
public class Apercu {
    /** Traits et carte, en Java2D, sur une image à part. */
    static final class Plume implements Planche.Crayon {
        final Graphics2D g;
        final float u;
        Plume(BufferedImage i, float u) {
            g = i.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            this.u = u;
        }
        public void carte(float x, float y, float w, float h, double cx, double cz, float ppb) {
            Shape c = g.getClip();
            g.clipRect(Math.round(x * u), Math.round(y * u), Math.round(w * u), Math.round(h * u));
            for (int px = Math.round(x * u); px < (x + w) * u; px += 3) for (int py = Math.round(y * u); py < (y + h) * u; py += 3) {
                double wx = cx + (px / u - x - w / 2) / ppb, wz = cz + (py / u - y - h / 2) / ppb, n = Math.sin(wx / 31) + Math.cos(wz / 23) + Math.sin((wx + wz) / 57) * 1.4;
                g.setColor(n > 1.9 ? new Color(52, 88, 150) : n > 1.7 ? new Color(200, 188, 130) : new Color(70 + (int) (n * 9), 108 + (int) (n * 12), 52));
                g.fillRect(px, py, 3, 3);
            }
            g.setClip(c);
        }
        public void trait(float[] p, float l, int c) {
            Path2D.Float d = new Path2D.Float();
            for (int i = 0; i + 1 < p.length; i += 2) if (i == 0) d.moveTo(p[0] * u, p[1] * u); else d.lineTo(p[i] * u, p[i + 1] * u);
            g.setColor(new Color(c, true));
            g.setStroke(new BasicStroke(l * u, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(d);
        }
        final java.util.ArrayDeque<Shape> clips = new java.util.ArrayDeque<>();
        public void cadre(float x, float y, float w, float h) {
            clips.push(g.getClip() == null ? new Rectangle(0, 0, 9999, 9999) : g.getClip());
            g.clipRect(Math.round(x * u), Math.round(y * u), Math.round(w * u), Math.round(h * u));
        }
        public void fin() { g.setClip(clips.pop()); }
    }

    static void pose(Toile t, BufferedImage o) {
        int L = o.getWidth(), H = o.getHeight();
        int[] p = o.getRGB(0, 0, L, H, null, 0, L);
        for (Toile.Lot l : t.lots) for (int q = l.debut; q < l.fin; q++) {
            float x0 = t.v[q * 8], y0 = t.v[q * 8 + 1], x1 = t.v[q * 8 + 2], y1 = t.v[q * 8 + 3], u0 = t.v[q * 8 + 4], v0 = t.v[q * 8 + 5], u1 = t.v[q * 8 + 6], v1 = t.v[q * 8 + 7];
            if (l.image instanceof BufferedImage im) {
                Graphics2D g = o.createGraphics();
                o.setRGB(0, 0, L, H, p, 0, L);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(im, (int) x0, (int) y0, (int) x1, (int) y1, (int) (u0 * im.getWidth()), (int) (v0 * im.getHeight()), (int) (u1 * im.getWidth()), (int) (v1 * im.getHeight()), null);
                g.dispose();
                o.getRGB(0, 0, L, H, p, 0, L);
                continue;
            }
            int a = t.c[q * 4], b = t.c[q * 4 + 1], c = t.c[q * 4 + 2], d = t.c[q * 4 + 3];
            for (int y = Math.max(0, (int) y0); y < Math.min(H, y1); y++) for (int x = Math.max(0, (int) x0); x < Math.min(L, x1); x++) {
                float fx = (x + .5f - x0) / (x1 - x0), fy = (y + .5f - y0) / (y1 - y0);
                float al = (t.atlas.a[(int) ((v0 + (v1 - v0) * fy) * Atlas.T) * Atlas.T + (int) ((u0 + (u1 - u0) * fx) * Atlas.T)] & 255) / 255f;
                if (al == 0) continue;
                int col = a == b && b == c && c == d ? a : Toile.melange(Toile.melange(a, b, fy), Toile.melange(d, c, fy), fx), i = y * L + x, r = 0xFF000000;
                al *= (col >>> 24) / 255f;
                for (int s = 0; s < 24; s += 8) r |= Math.round((p[i] >> s & 255) * (1 - al) + (col >> s & 255) * al) << s;
                p[i] = r;
            }
        }
        o.setRGB(0, 0, L, H, p, 0, L);
    }

    static CompoundTag noeud(long id, int x, int y, int z, boolean auto) {
        CompoundTag t = new CompoundTag();
        t.putLong("id", id); t.putString("dim", "minecraft:overworld"); t.putInt("x", x); t.putInt("y", y); t.putInt("z", z); t.putBoolean("auto", auto);
        return t;
    }

    static CompoundTag voie(long id, String nom, String type, int sens, int large, boolean pietons, int[][] ov, long... n) {
        CompoundTag t = new CompoundTag();
        t.putLong("id", id); t.putString("name", nom); t.putString("type", type); t.putString("dim", "minecraft:overworld"); t.putInt("dir", sens); t.putInt("width", large); t.putBoolean("nocar", pietons);
        t.putString("city", "Los Peritos"); t.putString("cp", "33000"); t.putLongArray("n", n);
        ListTag l = new ListTag();
        for (int[] o : ov) { CompoundTag c = new CompoundTag(); c.putString("k", o[0] == 0 ? "pont" : "tunnel"); c.putInt("a", o[1]); c.putInt("b", o[2]); l.add(c); }
        t.put("ov", l);
        return t;
    }

    static final List<String> ENVOIS = com.minephone.network.Net.ENVOIS;

    static GpsStudio.Monde monde() {
        CompoundTag t = new CompoundTag();
        ListTag n = new ListTag(), w = new ListTag();
        int[][] p = {{-170, 64, -60}, {-60, 64, -60}, {60, 66, -20}, {180, 64, -20}, {-60, 64, 90}, {60, 64, 90}, {-170, -64, 90}, {180, 64, 90}, {-20, 64, 10}, {5, 64, 35}, {-20, 64, 60}, {-45, 64, 35}};
        for (int i = 0; i < p.length; i++) n.add(noeud(i + 1, p[i][0], p[i][1], p[i][2], false));
        w.add(voie(100, "A6", "autoroute", 0, 12, false, new int[][]{{0, 120, 190}, {1, 250, 320}}, 1, 2, 3, 4));
        w.add(voie(101, "Rue de la Paix", "rue", 0, 6, false, new int[0][], 2, 5));
        w.add(voie(102, "Avenue du Casino", "avenue", 1, 6, false, new int[0][], 5, 6, 8));
        w.add(voie(103, "D12", "départementale", 0, 6, false, new int[0][], 3, 6));
        w.add(voie(104, "Chemin des vignes", "chemin", 0, 3, false, new int[0][], 7, 5));
        w.add(voie(105, "", "rond-point", 1, 5, false, new int[0][], 9, 10, 11, 12, 9));
        t.put("nodes", n);
        t.put("ways", w);
        Roads.load(t);
        List<CompoundTag> lieux = new ArrayList<>();
        String[][] l = {{"Banque de Los Peritos", "Banque"}, {"12 rue de la Paix", "Rue"}, {"Cinéma Le Grand Rex", "Cinéma"}, {"Mairie", "Lieu"}};
        for (int i = 0; i < l.length; i++) { CompoundTag c = noeud(200 + i, -60 + i * 40, 64, i * 30, false); c.putString("name", l[i][0]); c.putString("cat", l[i][1]); c.putBoolean("biz", i == 2); lieux.add(c); }
        return new GpsStudio.Monde() {
            public String dim() { return "minecraft:overworld"; }
            public double[] moi() { return new double[]{12, 65, 20}; }
            public List<Object[]> autres() { return List.<Object[]>of(new Object[]{"Yahiito", 90.0, 40.0}); }
            public boolean admin() { return true; }
            public List<CompoundTag> lieux() { return lieux; }
            public List<Mission> missions() { return List.of(new Mission("banque", true, "Va à la banque", "Ouvre un compte", Mission.LIEU, false, "", 0, 0, 0, 10, true), new Mission("mairie", true, "Va à la mairie", "Fais tes papiers", Mission.LIEU, true, "minecraft:overworld", 120, 64, -40, 12, true),
                    new Mission("explorer", true, "Explore le monde", "Promène-toi", Mission.DISTANCE, false, "", 0, 0, 0, 300, false), new Mission("choix", false, "Fais ton choix", "Rester ou fonder", Mission.JOUEUR, false, "", 0, 0, 0, 0, false)); }
            public String touche() { return "Ù"; }
            public void envoie(CompoundTag c) { ENVOIS.add(c.toString()); }
            public int bas() { return -63; }
        };
    }

    static CompoundTag equip(int x, int z, String k, String nom, long up, double w, int amps) {
        CompoundTag t = new CompoundTag();
        t.putLong("p", net.minecraft.core.BlockPos.asLong(x, 64, z)); t.putString("k", k); t.putInt("x", x); t.putInt("y", 64); t.putInt("z", z); t.putDouble("w", w); t.putInt("g", x > 300 ? 2 : 1);
        if (nom == null) { t.putDouble("max", 30000); if (k.equals("BATTERY")) t.putDouble("soc", .72); return t; }
        t.putString("n", nom); if (up != 0) t.putLong("up", up); t.putDouble("v", 228); t.putInt("a", amps); t.putDouble("av", Math.min(amps * 230, 26000)); t.putDouble("wh", 1_812_000 + w * 90); t.putDouble("used", 20_000 + w * 40); t.putInt("price", 22);
        return t;
    }

    /** Une petite ville : deux centrales, des pylônes, trois postes, trois TGBT et leurs logements. */
    static CompoundTag reseau(int pas) {
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag(), f = new ListTag();
        double k = 1 + .25 * Math.sin(pas / 9.0) + .1 * Math.sin(pas / 2.3);
        for (int i = 0; i < 6; i++) l.add(equip(-420 + i * 4, -160, i < 4 ? "DYNAMO" : "BATTERY", null, 0, i < 4 ? 14000 * k : 0, 0));
        l.add(equip(330, -230, "SOLAR", null, 0, 9000, 0));
        long[] py = new long[7];
        int[][] pp = {{-400, -150}, {-310, -140}, {-220, -130}, {-130, -120}, {-40, -110}, {60, -120}, {150, -110}};
        for (int i = 0; i < 7; i++) py[i] = net.minecraft.core.BlockPos.asLong(pp[i][0], 80, pp[i][1]);
        for (int i = 0; i < 6; i++) f.add(new LongArrayTag(new long[]{py[i], py[i + 1], 1, 0}));
        f.add(new LongArrayTag(new long[]{py[0], net.minecraft.core.BlockPos.asLong(-420, 64, -160), 1, 1}));
        String[] postes = {"Poste Centre-ville", "Poste du Port", "Poste des Vignes"};
        int[][] ps = {{-130, -60}, {60, -70}, {160, -60}};
        int n = 0;
        for (int i = 0; i < 3; i++) {
            CompoundTag p = equip(ps[i][0], ps[i][1], "POSTE", postes[i], 0, 21000 * k - i * 5000, 2000);
            l.add(p);
            f.add(new LongArrayTag(new long[]{py[i == 0 ? 3 : i + 4], p.getLong("p"), 1, 1}));
            if (i < 2) {
                CompoundTag g = equip(ps[i][0] - 40, ps[i][1] + 90, "TGBT", i == 0 ? "Résidence Bellevue" : "Tour du Port", p.getLong("p"), 11000 * k, 250);
                if (i == 1) { g.putString("cut", "main"); g.putDouble("w", 0); }
                l.add(g);
                for (int j = 0; j < 5; j++) {
                    CompoundTag c = equip(ps[i][0] - 80 + j * 18, ps[i][1] + 130 + j % 2 * 14, "PANEL", "Appartement " + (++n), g.getLong("p"), i == 1 ? 0 : (900 + j * 1300) * k, 39);
                    if (i == 1) c.putDouble("v", 0);
                    if (i == 0 && j == 4) c.putDouble("w", 8600);
                    l.add(c);
                }
            }
            for (int j = 0; j < 3; j++) {
                CompoundTag c = equip(ps[i][0] + 50 + j * 22, ps[i][1] + 40 + j * 30, "PANEL", "Maison " + (i * 3 + j + 1), p.getLong("p"), (500 + j * 900) * k, 39);
                if (i == 2 && j == 1) c.putString("cut", "quota");
                l.add(c);
            }
        }
        CompoundTag c0 = null, tg = null;
        for (Tag g : l) { CompoundTag c = (CompoundTag) g; if (c.getString("n").equals("Appartement 3")) c0 = c; if (c.getString("n").equals("Tour du Port")) tg = c; }
        c0.put("cs", liste(nbt("c", 2, "n", "Four", "a", 32, "pk", 0)));
        c0.getList("cs", 10).getCompound(0).putDouble("pk", 32.9);
        t.put("log", liste(nbt("ts", 1L, "p", c0.getLong("p"), "c", 2, "cn", "Four", "k", "circuit", "n", "Appartement 3", "t", "Trop d'appareils : 32,9 A sur 32 A", "d", "3 fours (7,6 kW)"),
                nbt("ts", 1L, "p", tg.getLong("p"), "c", -1, "k", "general", "n", "Tour du Port", "t", "Trop de puissance : 27,4 kW pour 23,0 kW", "d", "Appartement 9 (7,2 kW), Appartement 6 (6,8 kW), Appartement 7 (5,1 kW)"),
                nbt("ts", 1L, "p", 5L, "c", -1, "k", "cable", "n", "Câble", "t", "Un câble a fondu : 48,0 A sur 24 A", "d", "En 12, 64, -20. Il faut une section plus grosse."),
                nbt("ts", 1L, "p", c0.getLong("p"), "c", -1, "k", "abonnement", "n", "Appartement 3", "t", "Puissance souscrite dépassée : 7,7 kW pour 6,0 kW", "d", "Four (5,0 kW), Prises (2,3 kW)")));
        t.put("list", l);
        t.put("wires", f);
        return t;
    }

    static CompoundTag nbt(Object... kv) {
        CompoundTag t = new CompoundTag();
        for (int i = 0; i < kv.length; i += 2) {
            String k = (String) kv[i];
            Object v = kv[i + 1];
            if (v instanceof String x) t.putString(k, x); else if (v instanceof Boolean x) t.putBoolean(k, x); else if (v instanceof Integer x) t.putInt(k, x); else if (v instanceof Long x) t.putLong(k, x); else if (v instanceof Double x) t.putDouble(k, x); else t.put(k, (Tag) v);
        }
        return t;
    }

    static ListTag liste(CompoundTag... l) { ListTag r = new ListTag(); r.addAll(List.of(l)); return r; }

    /** Données inventées pour les sites. */
    static void donnees(boolean connecte) {
        ListTag h = new ListTag();
        long[] m = {250000, -4550, -1290, 15000, -25000, -899, 15000, -6400, 15000, -1999};
        String[] n = {"Aide à l'installation", "Station du Port", "Boulangerie", "Salaire Policier", "Permis de conduire", "MineGram", "Salaire Policier", "Le Grand Rex", "Salaire Policier", "Kebab de la place"};
        long bal = 0;
        for (int i = 0; i < m.length; i++) { h.add(nbt("amt", m[i], "label", n[i], "ts", (long) i)); bal += m[i]; }
        com.minephone.client.ClientEco.bank = nbt("bal", bal, "iban", "FR76 3000 4028 3798 7654 3210 943", "hist", h);
        com.minephone.client.ClientEco.player = "Bready";
        com.minephone.client.ClientEco.loaded = true;
        com.minephone.client.ClientEco.admin = true;
        com.minephone.client.ClientEco.allowed = "op";
        com.minephone.client.ClientEco.email = connecte ? "bready@minemail.fr" : "";
        com.minephone.client.ClientEco.role = connecte ? "agent" : "";
        com.minephone.client.ClientEco.id = nbt("nom", "Martin", "prenom", "Bready", "sexe", "X", "naissance", "14/07/1998", "lieu", "Los Peritos", "taille", "178 cm", "numero", "20 1003 4412", "delivre", 1L);
        com.minephone.client.ClientEco.permit = nbt("nom", "Martin", "prenom", "Bready", "naissance", "14/07/1998", "lieu", "Los Peritos", "numero", "13AA00442", "delivre", 1L, "valid", true, "points", 9, "log", liste(nbt("pts", -3, "reason", "Excès de vitesse de 32 km/h", "ts", 1L)));
        var e = com.minephone.client.ClientEco.vfines;
        e.clear();
        e.add(nbt("id", 412L, "open", true, "plate", "AB-123-CD", "speed", 82, "limit", 50, "ts", 1L, "model", "Peugeot 208", "label", "Rue de la Paix", "amt", 13500L));
        e.add(nbt("id", 398L, "open", false, "plate", "AB-123-CD", "speed", 58, "limit", 50, "ts", 1L, "model", "Peugeot 208", "label", "Avenue du Casino", "amt", 6800L));
        var f = com.minephone.client.ClientEco.fines;
        f.clear();
        f.add(nbt("id", 1L, "motif", "Stationnement gênant", "ts", 1L, "agent", "Yahiito", "amt", 3500L, "paid", false));
        com.minephone.client.ClientEco.agent = nbt("vfines", liste(e.get(0).copy()), "people", liste(nbt("name", "Yahiito", "uuid", "u1", "id", com.minephone.client.ClientEco.id, "fines", liste(f.get(0).copy()))));
        com.minephone.client.ClientEco.cg = nbt("veh", true, "list", liste(nbt("plate", "AB-123-CD", "model", "Peugeot 208", "owner", "Bready", "date", 1L)));
        var fa = com.minephone.client.ClientEco.factures;
        fa.clear();
        fa.add(nbt("id", 1L, "k", "e", "nom", "Maison de Léa", "q", 48200.0, "amt", 964L, "ts", 1L));
        fa.add(nbt("id", 2L, "k", "w", "nom", "Maison de Léa", "q", 3150.0, "amt", 1260L, "ts", 1L, "coupe", true));
        fa.add(nbt("id", 3L, "k", "e", "nom", "Appartement 4", "q", 21000.0, "amt", 420L, "ts", 1L, "paye", true, "payeTs", 1L));
        var in = com.minephone.client.ClientEco.inbox;
        in.clear();
        in.add(nbt("id", 1L, "from", "mairie@losperitos.fr", "subj", "Ta candidature est acceptée", "body", "Bonjour Bready,\n\nTa candidature au poste de policier est acceptée. Présente-toi demain matin au commissariat avec ta carte d'identité.\n\nLa mairie", "ts", 1L, "read", false));
        in.add(nbt("id", 2L, "from", "yahiito@minemail.fr", "subj", "Ce soir au cinéma ?", "body", "Séance de 20 h au Grand Rex, tu viens ?", "ts", 1L, "read", true));
        in.add(nbt("id", 3L, "from", "conseiller@creditcraft.fr", "subj", "Bienvenue chez CréditCraft", "body", "Ton compte est ouvert.", "ts", 1L, "read", true));
        var J = com.minephone.client.ClientJobs.offers;
        J.clear();
        J.add(nbt("id", 1L, "name", "Policier", "tag", "Police", "salary", 15000L, "desc", "Patrouille, contrôles de vitesse et aide aux habitants. Uniforme et véhicule fournis. Permis obligatoire et bonne présentation.", "place", "Commissariat", "places", 6, "taken", 4, "open", true));
        J.add(nbt("id", 2L, "name", "Électricien", "tag", "Énergie", "salary", 18000L, "desc", "Entretien des postes électriques, des TGBT et des lignes de la ville.", "company", "Volt & Co", "biz", "b1", "place", "Rue de la Paix", "places", 0, "taken", 1, "open", true));
        J.add(nbt("id", 3L, "name", "Projectionniste", "tag", "Cinéma", "salary", 9000L, "desc", "Lancement des séances et accueil du public.", "company", "Le Grand Rex", "biz", "b2", "place", "Avenue du Casino", "places", 1, "taken", 1, "open", true));
        com.minephone.client.ClientJobs.loaded = com.minephone.client.ClientJobs.admin = true;
        com.minephone.client.ClientJobs.companies.clear();
        com.minephone.client.ClientJobs.companies.add(nbt("id", "b1", "name", "Volt & Co", "act", "Électricité", "addr", "12 Rue de la Paix", "bal", 1250000L));
        com.minephone.client.ClientJobs.apps.clear();
        com.minephone.client.ClientJobs.apps.add(nbt("id", 9L, "job", 2L, "status", "wait", "name", "Yahiito", "email", "yahiito@minemail.fr", "text", "J'ai fini la formation d'électricien et je connais bien le réseau de la ville.", "ts", 1L));
        com.minephone.client.ClientJobs.myApps.clear();
        com.minephone.client.ClientJobs.myApps.add(nbt("id", 8L, "job", 1L, "status", "wait"));
        com.minephone.client.ClientPhone.gramMe = connecte ? "bready" : "";
        com.minephone.client.ClientPhone.gramKey = "k1";
        com.minephone.client.ClientPhone.gramNames = nbt("k1", "bready", "k2", "yahiito", "k3", "mairie_losperitos", "k4", "legrandrex");
        com.minephone.client.ClientPhone.gramFollowing.add("k2");
        com.minephone.client.ClientPhone.gramPosts.clear();
        ListTag likes = new ListTag(); likes.add(StringTag.valueOf("k1")); likes.add(StringTag.valueOf("k3"));
        com.minephone.client.ClientPhone.gramPosts.add(nbt("id", 5L, "f", "k2", "p", 3L, "cap", "Coucher de soleil depuis le toit de la tour du Port, la ville s'allume poste par poste.", "likes", likes, "com", liste(nbt("name", "bready", "tx", "Magnifique !"))));
        com.minephone.client.ClientWifi.pcPhotos = new long[]{1, 2, 3, 4, 5, 6, 7};
        com.minephone.client.ClientWifi.box = new CompoundTag();
        com.minephone.client.Lumi.admin = true;
        com.minephone.client.Lumi.CUSTOM.clear();
        com.minephone.client.Lumi.CUSTOM.add(nbt("id", 1L, "name", "Météo", "phrases", "quel temps fait-il | la météo", "replies", "Il fait beau, {joueur}.", "actions", "app:meteo ; dire:Prends un parapluie"));
    }

    static Planche planche(String nom) {
        if (nom.startsWith("web") || nom.startsWith("tel")) {
            donnees(!nom.contains("-"));
            return new com.minephone.client.pc.Navigateur(nom.substring(3).replace("-", ""), nom.startsWith("tel"));
        }
        if (nom.startsWith("pc") || nom.startsWith("clair")) {
            donnees(true);
            String[] l = nom.split("[+]");
            return new com.minephone.client.pc.Ecran(nom.startsWith("clair"), java.util.Arrays.copyOfRange(l, 1, l.length));
        }
        if (nom.equals("carte") || nom.equals("permis")) {
            donnees(true);
            return new com.minephone.client.pc.Papiers(nom.equals("carte") ? com.minephone.client.ClientEco.id : com.minephone.client.ClientEco.permit, nom.equals("permis"));
        }
        if (nom.startsWith("store")) {
            java.util.Set<String> pris = new java.util.HashSet<>(List.of("gps"));
            return new com.minephone.client.pc.Store(new com.minephone.client.pc.Store.Poste() {
                public boolean installee(String id) { return com.minephone.client.pc.PcApps.de(id).base() || pris.contains(id); }
                public void installe(String id, boolean oui) { ENVOIS.add((oui ? "installe " : "retire ") + id); if (oui) pris.add(id); else pris.remove(id); }
                public void ouvre(String id) { ENVOIS.add("ouvre " + id); }
                public boolean enLigne() { return !nom.equals("store-hors"); }
                public boolean admin() { return true; }
            });
        }
        if (nom.startsWith("reseau")) {
            var r = new com.electricity.client.ReseauPc(new com.electricity.client.ReseauPc.Monde() {
                public double[] moi() { return new double[]{0, 0}; }
                public void envoie(CompoundTag c) { ENVOIS.add(c.toString()); }
            });
            if (nom.equals("reseau-non")) { CompoundTag c = new CompoundTag(); c.putBoolean("refused", true); r.recoit(c); }
            else if (nom.equals("reseau-vide")) r.recoit(new CompoundTag());
            else for (int i = 0; i < 200; i++) r.recoit(reseau(i));
            return r;
        }
        if (nom.startsWith("tableau")) {
            var r = new com.minephone.client.pc.Tableau(c -> ENVOIS.add(c.toString()));
            r.recoit(tableau());
            return r;
        }
        if (nom.startsWith("eau")) {
            var r = new com.electricity.client.EauPc(new com.electricity.client.ReseauPc.Monde() {
                public double[] moi() { return new double[]{0, 0}; }
                public void envoie(CompoundTag c) { ENVOIS.add(c.toString()); }
            });
            if (nom.equals("eau-vide")) r.recoit(new CompoundTag());
            else for (int i = 0; i < 200; i++) r.recoit(eau(i));
            return r;
        }
        return new GpsStudio(monde());
    }

    static CompoundTag tableau() {
        CompoundTag t = new CompoundTag();
        String[] n = {"Léa Martin", "Yahiito", "Bready", "Hugo Petit"}, m = {"Policière", "", "Électricien", "Éboueur"};
        ListTag j = new ListTag(), me = new ListTag(), jo = new ListTag(), ri = new ListTag(), in = new ListTag();
        for (int i = 0; i < 4; i++) {
            j.add(nbt("nom", n[i], "jeu", i == 0 ? "lea_38" : n[i], "metier", m[i], "dim", i == 3 ? "the_nether" : "overworld", "p", net.minecraft.core.BlockPos.asLong(i * 240 - 300, 64, 90 * i), "solde", 184250L * (4 - i), "poche", 4500L * i, "ping", 30 + i * 70, "vie", 20 - i * 5));
            me.add(nbt("nom", new String[]{"Policier", "Électricien", "Éboueur", "Projectionniste"}[i], "biz", i == 3 ? "Le Grand Rex" : "", "n", 3 - i, "la", i == 0 ? 1 : 0, "places", 4, "salaire", 15000L));
            ri.add(nbt("n", n[i], "v", 184250L * (4 - i)));
            in.add(nbt("k", new String[]{"courant", "eau", "urgence", "courant"}[i], "ts", 1798500000000L - i * 5_000_000L, "n", "Appartement " + (i + 1), "t", new String[]{"Trop d'appareils : 21,4 A sur 16 A", "Fuite possible : 1 240 L depuis hier", "15, Personne inconsciente : personne en route", "Un câble a fondu"}[i], "p", net.minecraft.core.BlockPos.asLong(100, 64, 20), "dim", "overworld"));
        }
        for (int i = 0; i < 24; i++) jo.add(nbt("j", String.format("2026-12-%02d", i + 5), "p", 1400000L + i * 31000L, "e", 800000L + i * 9000L));
        t.put("joueurs", j); t.put("metiers", me); t.put("jours", jo); t.put("riches", ri); t.put("biz", ri.copy()); t.put("incidents", in);
        ListTag bu = new ListTag();
        for (int i = 0; i < 4; i++) bu.add(nbt("id", 12L - i, "ts", 1798500000000L - i * 9_000_000L, "nom", n[i], "genre", new String[]{"Véhicule", "Argent", "Affichage", "Plantage"}[i], "texte", "La voiture traverse le sol quand je me gare devant la mairie, il faut se reconnecter pour la retrouver.", "pos", net.minecraft.core.BlockPos.asLong(120, 64, -48), "dim", "overworld", "ips", 84, "ping", 35, "version", "2.33.0", "statut", new String[]{"Nouveau", "En cours", "Corrigé", "Pas un bug"}[i]));
        t.put("bugs", bu);
        t.putInt("places", 20); t.putFloat("ms", 23.4f); t.putLong("comptes", 2113000); t.putLong("entreprises", 1007000); t.putLong("billets", 27000); t.putInt("nbComptes", 17);
        return t;
    }

    static CompoundTag eau(int s) {
        CompoundTag t = new CompoundTag();
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag(), h = new net.minecraft.nbt.ListTag();
        String[] n = {"Résidence du Port", "Appartement 1", "Appartement 2", "Appartement 10", "Maison de Léa", "Boulangerie", "Garage"}, c = {"", "", "reseau", "", "", "limite", "vanne"};
        for (int i = 0; i < n.length; i++) {
            CompoundTag e = new CompoundTag();
            e.putLong("p", net.minecraft.core.BlockPos.asLong(i * 34 - 90, 64, (i * 53) % 110 - 50));
            if (i > 0 && i < 4) e.putLong("up", net.minecraft.core.BlockPos.asLong(-90, 64, -50));
            e.putString("n", n[i]);
            e.putString("cut", c[i]);
            boolean coule = c[i].isEmpty() && i != 3 && s % 60 > i * 6;
            e.putDouble("d", coule ? 12 + 7 * i : 0);
            e.putInt("o", coule ? 1 + i % 3 : 0);
            e.putDouble("l", 1240.0 * (i + 1) * (i + 2) * 3 + s);
            e.putDouble("u", 830.0 * (i + 1) + s);
            e.putInt("prix", 400);
            e.putDouble("max", i == 5 ? 4000 : 0);
            e.putBoolean("ok", i != 3);
            e.putBoolean("fuite", i == 4);
            l.add(e);
        }
        String[][] x = {{"fuite", "Maison de Léa", "L'eau coule sans arrêt : robinet oublié ou fuite"}, {"limite", "Boulangerie", "Limite atteinte : 4 m³"}, {"reseau", "Appartement 2", "Eau coupée à distance par Bready"}, {"ouvert", "Appartement 1", "Eau remise par Bready"}};
        for (int i = 0; i < x.length; i++) {
            CompoundTag e = new CompoundTag();
            e.putString("k", x[i][0]);
            e.putString("n", x[i][1]);
            e.putString("t", x[i][2]);
            e.putLong("ts", 1798300000000L - i * 5400000L);
            h.add(e);
        }
        t.put("list", l);
        t.put("log", h);
        return t;
    }

    public static void main(String[] a) throws Exception {
        Toile t = new Toile(Toile.class::getResourceAsStream);
        int L = Integer.parseInt(a[1].split("x")[0]), H = Integer.parseInt(a[1].split("x")[1]);
        for (int i = 2; i < a.length; i++) {
            String[] s = a[i].split("=", 2), q = s[1].split(":", 2);
            ENVOIS.clear();
            Planche.theme(!q[0].endsWith("~"), Planche.BLEU_DEPART); // ~ : thème clair
            Planche p = planche(q[0].replace("~", ""));
            Ui ui = new Ui(t);
            BufferedImage o = null;
            String[] clics = q.length > 1 && !q[1].isEmpty() ? q[1].split(";") : new String[0];
            float mx = -1, my = -1;
            for (int c = 0; c <= clics.length; c++) {
                for (int f = 0; f < 25; f++) {
                    ui.debut(L, H, mx, my, .05f);
                    o = new BufferedImage(L, H, BufferedImage.TYPE_INT_RGB);
                    p.rend(ui, new Plume(o, t.u), 0, 0, q[0].startsWith("tel") ? 410 : t.w, q[0].startsWith("tel") ? 800 : t.h);
                }
                if (c == clics.length) break;
                String k = clics[c];
                if (k.startsWith("m")) { // molette : mN sous la souris
                    p.molette(mx / t.u, my / t.u, Integer.parseInt(k.substring(1)));
                    continue;
                }
                if (k.startsWith("'")) { // texte dans le champ
                    p.foyer.value = k.substring(1);
                    continue;
                }
                int b = k.startsWith("d") ? 1 : 0;
                String[] xy = k.replace("d", "").split(",");
                mx = Float.parseFloat(xy[0]);
                my = Float.parseFloat(xy[1]);
                ui.debut(L, H, mx, my, .05f);
                p.rend(ui, new Plume(new BufferedImage(L, H, BufferedImage.TYPE_INT_RGB), t.u), 0, 0, q[0].startsWith("tel") ? 410 : t.w, q[0].startsWith("tel") ? 800 : t.h);
                if (b != 9) {
                    p.clic(mx, my, b);
                    ui.relache();
                    if (!ui.lache()) p.lache(mx / t.u, my / t.u, b);
                }
            }
            pose(t, o);
            ImageIO.write(o, "png", new File(a[0], s[0] + ".png"));
            System.out.println(s[0] + " : " + t.n + " rectangles" + (ENVOIS.isEmpty() ? "" : "\n   " + String.join("\n   ", ENVOIS)));
        }
        System.exit(0);
    }
}
