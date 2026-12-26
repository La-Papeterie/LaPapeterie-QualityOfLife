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

    static final List<String> ENVOIS = new ArrayList<>();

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

    static Planche planche(String nom) { return new GpsStudio(monde()); }

    public static void main(String[] a) throws Exception {
        Toile t = new Toile(Toile.class::getResourceAsStream);
        int L = Integer.parseInt(a[1].split("x")[0]), H = Integer.parseInt(a[1].split("x")[1]);
        for (int i = 2; i < a.length; i++) {
            String[] s = a[i].split("="), q = s[1].split(":", 2);
            ENVOIS.clear();
            Planche p = planche(q[0]);
            Ui ui = new Ui(t);
            BufferedImage o = null;
            String[] clics = q.length > 1 && !q[1].isEmpty() ? q[1].split(";") : new String[0];
            float mx = -1, my = -1;
            for (int c = 0; c <= clics.length; c++) {
                for (int f = 0; f < 25; f++) {
                    ui.debut(L, H, mx, my, .05f);
                    o = new BufferedImage(L, H, BufferedImage.TYPE_INT_RGB);
                    p.rend(ui, new Plume(o, t.u), 0, 24 / t.u, t.w, t.h - 24 / t.u);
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
                p.rend(ui, new Plume(new BufferedImage(L, H, BufferedImage.TYPE_INT_RGB), t.u), 0, 24 / t.u, t.w, t.h - 24 / t.u);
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
