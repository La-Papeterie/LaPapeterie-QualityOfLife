import java.util.*;
import java.util.jar.JarFile;
import org.objectweb.asm.*;

/**
 * Contrôle du jar final : une interface du mod qui porte le nom d'une méthode de Minecraft compile, mais plante en jeu (AbstractMethodError),
 * car Minecraft est renommé et pas l'interface. Usage : java -cp asm.jar tools/controle/Interfaces.java build/libs/mod.jar
 */
public class Interfaces {
    record C(String nom, String parent, List<String> interfaces, boolean concrete, Set<String> faites, Set<String> demandees) {}

    static final Map<String, C> L = new HashMap<>();

    public static void main(String[] a) throws Exception {
        try (JarFile j = new JarFile(a[0])) {
            for (var e : Collections.list(j.entries())) if (e.getName().endsWith(".class")) new ClassReader(j.getInputStream(e).readAllBytes()).accept(new ClassVisitor(Opcodes.ASM9) {
                C c;
                @Override public void visit(int v, int acc, String n, String s, String p, String[] i) { L.put(n, c = new C(n, p, List.of(i), (acc & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_INTERFACE)) == 0, new HashSet<>(), new HashSet<>())); }
                @Override public MethodVisitor visitMethod(int acc, String n, String d, String s, String[] x) {
                    ((acc & Opcodes.ACC_ABSTRACT) != 0 ? c.demandees : c.faites).add(n + d);
                    return null;
                }
            }, ClassReader.SKIP_CODE);
        }
        int mal = 0, vues = 0;
        for (C c : L.values()) if (c.concrete) {
            Set<String> faites = new HashSet<>(), demandees = new TreeSet<>();
            for (C k = c; k != null; k = L.get(k.parent)) {
                faites.addAll(k.faites);
                for (String i : k.interfaces) prend(i, faites, demandees);
            }
            vues++;
            demandees.removeIf(m -> faites.contains(m.substring(m.indexOf(' ') + 1)));
            for (String m : demandees) {
                System.out.println("MANQUE " + c.nom + " <- " + m);
                mal++;
            }
        }
        System.out.println(vues + " classes, " + mal + " manques");
        System.exit(mal == 0 ? 0 : 1);
    }

    static void prend(String i, Set<String> faites, Set<String> demandees) {
        C k = L.get(i);
        if (k == null) return; // interface de Minecraft ou d'une bibliothèque : bien renommée
        faites.addAll(k.faites);
        for (String m : k.demandees) demandees.add(i + " " + m);
        for (String p : k.interfaces) prend(p, faites, demandees);
    }
}
