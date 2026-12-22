import fr.lapapeterie.qualityoflife.client.menu.ui.*;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL32C.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.*;
import java.nio.file.*;

/** Vrai nuanceur + vrai flou sur la carte graphique, fenêtre cachée ; comparé au rendu calculé. */
public class EssaiGL {
    static int sh(int type, String f) throws Exception {
        int s = glCreateShader(type); glShaderSource(s, Files.readString(Path.of(f))); glCompileShader(s);
        System.out.println(f.substring(f.lastIndexOf('/') + 1) + " : " + (glGetShaderi(s, GL_COMPILE_STATUS) == 1 ? "ok" : "ECHEC") + " " + glGetShaderInfoLog(s)); return s;
    }
    static int tex(int w, int h, ByteBuffer d, int filtre) {
        int t = glGenTextures(); glBindTexture(GL_TEXTURE_2D, t); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, d);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, filtre); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filtre);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE); return t;
    }
    static int[] fbo(int w, int h) { int t = tex(w, h, null, GL_LINEAR), f = glGenFramebuffers(); glBindFramebuffer(GL_FRAMEBUFFER, f); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, t, 0); return new int[]{f, t, w, h}; }
    static void copie(int[] a, int[] b) { glBindFramebuffer(GL_READ_FRAMEBUFFER, a[0]); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, b[0]); glBlitFramebuffer(0, 0, a[2], a[3], 0, 0, b[2], b[3], GL_COLOR_BUFFER_BIT, GL_LINEAR); }

    public static void main(String[] a) throws Exception {
        int L = 1920, H = 1080; double gui = 3;
        GLFW.glfwInit(); GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, 0); GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3); GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 2);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE); GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, 1);
        long win = GLFW.glfwCreateWindow(64, 64, "essai", 0, 0); GLFW.glfwMakeContextCurrent(win); GL.createCapabilities(); System.out.println(glGetString(GL_RENDERER));
        int p = glCreateProgram(); glAttachShader(p, sh(GL_VERTEX_SHADER, a[0] + "/menu.vsh")); glAttachShader(p, sh(GL_FRAGMENT_SHADER, a[0] + "/menu.fsh"));
        glBindAttribLocation(p, 0, "Position"); glBindAttribLocation(p, 1, "UV0"); glBindAttribLocation(p, 2, "Color"); glLinkProgram(p); System.out.println("liaison " + glGetProgrami(p, GL_LINK_STATUS));
        for (String n : new String[]{"ModelViewMat", "ProjMat", "ColorModulator", "Sampler0"}) if (glGetUniformLocation(p, n) < 0) System.out.println("absent : " + n);
        glBindVertexArray(glGenVertexArrays()); int vbo = glGenBuffers(); glBindBuffer(GL_ARRAY_BUFFER, vbo);
        Toile t = new Toile(EssaiGL.class::getResourceAsStream);
        int atlas = 0;
        for (String nom : new String[]{"accueil", "echap", "options"}) {
            Ui ui = new Ui(t); Page pg = Apercu.page(nom); int[] jeu = fbo(L, H);
            BufferedImage f = new BufferedImage(L, H, BufferedImage.TYPE_INT_RGB); f.createGraphics().drawImage(ImageIO.read(new File(a[1])), 0, 0, L, H, null);
            ByteBuffer b = BufferUtils.createByteBuffer(L * H * 4); for (int y = H - 1; y >= 0; y--) for (int x = 0; x < L; x++) { int c = f.getRGB(x, y); b.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) 255); } b.flip();
            glBindTexture(GL_TEXTURE_2D, jeu[1]); glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, L, H, GL_RGBA, GL_UNSIGNED_BYTE, b);
            int flou = -1;
            if (!nom.equals("accueil")) { int[][] e = new int[5][]; for (int i = 0; i < 5; i++) e[i] = fbo(L >> i + 1, H >> i + 1); copie(jeu, e[0]); for (int i = 0; i < 4; i++) copie(e[i], e[i + 1]); for (int i = 4; i > 0; i--) copie(e[i], e[i - 1]); flou = e[0][1]; }
            for (int i = 0; i < 40; i++) { ui.debut(L, H, -1, -1, .05f); if (flou >= 0) t.image(flou, true, 0, 0, t.w + 1, t.h + 1, 0, 1, 1, 0, 0xFFFFFFFF); pg.dessine(ui); }
            ByteBuffer at = BufferUtils.createByteBuffer(Atlas.T * Atlas.T * 4); for (byte v : t.atlas.a) at.putInt((v & 255) << 24 | 0xFFFFFF); at.flip(); atlas = tex(Atlas.T, Atlas.T, at, GL_NEAREST);
            glBindFramebuffer(GL_FRAMEBUFFER, jeu[0]); glViewport(0, 0, L, H); glUseProgram(p); glEnable(GL_BLEND); glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ZERO);
            FloatBuffer m = BufferUtils.createFloatBuffer(16);
            glUniformMatrix4fv(glGetUniformLocation(p, "ProjMat"), false, new Matrix4f().setOrtho(0, (float) (L / gui), (float) (H / gui), 0, 1000, 21000).get(m)); glUniformMatrix4fv(glGetUniformLocation(p, "ModelViewMat"), false, new Matrix4f().translation(0, 0, -11000).get(m));
            float k = (float) (1 / gui);
            for (Toile.Lot l : t.lots) {
                glBindTexture(GL_TEXTURE_2D, l.image == null ? atlas : (Integer) l.image); glUniform4f(glGetUniformLocation(p, "ColorModulator"), 1, 1, 1, l.opaque ? 2 : 1);
                ByteBuffer v = BufferUtils.createByteBuffer((l.fin - l.debut) * 6 * 24); int[] cx = {0, 0, 2, 0, 2, 2}, cy = {1, 3, 3, 1, 3, 1}, cc = {0, 1, 2, 0, 2, 3};
                for (int q = l.debut; q < l.fin; q++) for (int s = 0; s < 6; s++) { int c = t.c[q * 4 + cc[s]]; v.putFloat(t.v[q * 8 + cx[s]] * k).putFloat(t.v[q * 8 + cy[s]] * k).putFloat(0).putFloat(t.v[q * 8 + 4 + cx[s]]).putFloat(t.v[q * 8 + 4 + cy[s]]).put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) (c >>> 24)); }
                v.flip(); glBufferData(GL_ARRAY_BUFFER, v, GL_STREAM_DRAW); glVertexAttribPointer(0, 3, GL_FLOAT, false, 24, 0); glVertexAttribPointer(1, 2, GL_FLOAT, false, 24, 12); glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, 24, 20);
                for (int i = 0; i < 3; i++) glEnableVertexAttribArray(i); glDrawArrays(GL_TRIANGLES, 0, (l.fin - l.debut) * 6);
            }
            ByteBuffer r = BufferUtils.createByteBuffer(L * H * 4); glReadPixels(0, 0, L, H, GL_RGBA, GL_UNSIGNED_BYTE, r); BufferedImage o = new BufferedImage(L, H, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < H; y++) for (int x = 0; x < L; x++) { int i = ((H - 1 - y) * L + x) * 4; o.setRGB(x, y, (r.get(i) & 255) << 16 | (r.get(i + 1) & 255) << 8 | r.get(i + 2) & 255); }
            ImageIO.write(o, "png", new File(a[2], "gl_" + nom + ".png"));
            if (flou < 0) { BufferedImage c = Apercu.rend(t, f); int max = 0, n = 0; for (int y = 0; y < H; y++) for (int x = 0; x < L; x++) for (int s = 0; s < 24; s += 8) { int d = Math.abs((c.getRGB(x, y) >> s & 255) - (o.getRGB(x, y) >> s & 255)); max = Math.max(max, d); if (d > 4) n++; } System.out.println(nom + " : écart max " + max + ", " + n + " valeurs à plus de 4"); }
            System.out.println(nom + " erreur GL " + glGetError());
        }
        GLFW.glfwDestroyWindow(win); GLFW.glfwTerminate();
    }
}
