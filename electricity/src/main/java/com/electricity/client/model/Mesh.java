package com.electricity.client.model;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/**
 * Maillage fait dans Blender (tools/blender/modeles.py), en blocs, face au nord. Fichier : nombre de quads, puis 4 sommets par quad de 8 flottants
 * (x y z u v nx ny nz). Un triangle répète son dernier sommet.
 */
public final class Mesh {
   static final int STRIDE = 8;
   final List<float[]> quads;

   private Mesh(List<float[]> quads) {
      this.quads = quads;
   }

   public static Mesh load(String name) {
      String path = "/assets/electricity/meshes/" + name + ".mesh";
      try (InputStream raw = Mesh.class.getResourceAsStream(path)) {
         if (raw == null) {
            throw new IOException("maillage absent : " + path);
         }

         DataInputStream in = new DataInputStream(new BufferedInputStream(raw));
         int n = in.readInt();
         List<float[]> quads = new ArrayList<>(n);
         for (int q = 0; q < n; q++) {
            float[] v = new float[4 * STRIDE];
            for (int i = 0; i < v.length; i++) {
               v[i] = in.readFloat();
            }

            quads.add(v);
         }

         return new Mesh(quads);
      } catch (IOException e) {
         throw new UncheckedIOException(e);
      }
   }

   /** Groupe facultatif d'un modèle (verre, ampoule...) : vide s'il n'existe pas. */
   static Mesh optional(String name) {
      return Mesh.class.getResource("/assets/electricity/meshes/" + name + ".mesh") == null ? new Mesh(List.of()) : load(name);
   }

   static Mesh of(List<float[]> quads) {
      return new Mesh(quads);
   }

   static Mesh join(Mesh... parts) {
      List<float[]> all = new ArrayList<>();
      for (Mesh m : parts) {
         all.addAll(m.quads);
      }

      return new Mesh(all);
   }

   /** Même maillage, décalé (en pixels). */
   Mesh moved(float dx, float dy, float dz) {
      List<float[]> out = new ArrayList<>(this.quads.size());
      for (float[] q : this.quads) {
         float[] v = q.clone();
         for (int i = 0; i < 4 * STRIDE; i += STRIDE) {
            v[i] += dx / 16;
            v[i + 1] += dy / 16;
            v[i + 2] += dz / 16;
         }

         out.add(v);
      }

      return new Mesh(out);
   }

   /** Même maillage, tourné autour du centre du bloc. */
   Mesh turned(Matrix4fc m) {
      List<float[]> out = new ArrayList<>(this.quads.size());
      Vector3f p = new Vector3f();
      for (float[] q : this.quads) {
         float[] v = q.clone();
         for (int i = 0; i < 4 * STRIDE; i += STRIDE) {
            m.transformPosition(p.set(v[i] - 0.5F, v[i + 1] - 0.5F, v[i + 2] - 0.5F));
            v[i] = p.x + 0.5F;
            v[i + 1] = p.y + 0.5F;
            v[i + 2] = p.z + 0.5F;
            m.transformDirection(p.set(v[i + 5], v[i + 6], v[i + 7])).normalize();
            v[i + 5] = p.x;
            v[i + 6] = p.y;
            v[i + 7] = p.z;
         }

         out.add(v);
      }

      return new Mesh(out);
   }

   /** Quads ordinaires du jeu : marchent avec tous les moteurs de rendu. {@code shade} faux = l'éclairage est déjà cuit dans la texture. */
   List<BakedQuad> bake(TextureAtlasSprite sprite, boolean shade) {
      List<BakedQuad> out = new ArrayList<>(this.quads.size());
      for (float[] q : this.quads) {
         int[] data = new int[32];
         float nx = 0.0F;
         float ny = 0.0F;
         float nz = 0.0F;
         for (int i = 0; i < 4; i++) {
            int a = i * STRIDE;
            int b = i * 8;
            data[b] = Float.floatToRawIntBits(q[a]);
            data[b + 1] = Float.floatToRawIntBits(q[a + 1]);
            data[b + 2] = Float.floatToRawIntBits(q[a + 2]);
            data[b + 3] = -1;
            data[b + 4] = Float.floatToRawIntBits(sprite.getU(q[a + 3] * 16.0F));
            data[b + 5] = Float.floatToRawIntBits(sprite.getV(q[a + 4] * 16.0F));
            data[b + 7] = (byte)(q[a + 5] * 127.0F) & 255 | ((byte)(q[a + 6] * 127.0F) & 255) << 8 | ((byte)(q[a + 7] * 127.0F) & 255) << 16;
            nx += q[a + 5];
            ny += q[a + 6];
            nz += q[a + 7];
         }

         out.add(new BakedQuad(data, -1, Direction.getNearest(nx, ny, nz), sprite, shade));
      }

      return out;
   }
}
