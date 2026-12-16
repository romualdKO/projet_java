package com.esatic.neondrift.client.render3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javafx.scene.shape.TriangleMesh;

/** Génère un rocher facetté : icosphère subdivisée dont chaque sommet est déformé (bosses fractales). */
final class RockModel {

    private RockModel() { }

    static TriangleMesh create(long seed, int size, double radius) {
        Random rnd = new Random(seed * 7919L + 13);
        double t = (1 + Math.sqrt(5)) / 2;
        double[][] base = {{-1, t, 0}, {1, t, 0}, {-1, -t, 0}, {1, -t, 0}, {0, -1, t}, {0, 1, t},
            {0, -1, -t}, {0, 1, -t}, {t, 0, -1}, {t, 0, 1}, {-t, 0, -1}, {-t, 0, 1}};
        int[][] f = {{0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4},
            {11, 10, 2}, {10, 7, 6}, {7, 1, 8}, {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9},
            {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}};

        List<double[]> verts = new ArrayList<>();
        List<Double> bump = new ArrayList<>();
        for (double[] v : base) {
            verts.add(normalize(v));
            bump.add(0.78 + rnd.nextDouble() * 0.32);
        }
        List<int[]> faces = new ArrayList<>(List.of(f));
        int levels = size == 1 ? 1 : 2;
        for (int l = 0; l < levels; l++) {
            Map<Long, Integer> mids = new HashMap<>();
            List<int[]> next = new ArrayList<>();
            for (int[] face : faces) {
                int a = mid(face[0], face[1], verts, bump, mids, rnd, l);
                int b = mid(face[1], face[2], verts, bump, mids, rnd, l);
                int c = mid(face[2], face[0], verts, bump, mids, rnd, l);
                next.add(new int[] {face[0], a, c});
                next.add(new int[] {face[1], b, a});
                next.add(new int[] {face[2], c, b});
                next.add(new int[] {a, b, c});
            }
            faces = next;
        }

        double sx = 0.86 + rnd.nextDouble() * 0.3; // rocher légèrement allongé
        double sy = 0.78 + rnd.nextDouble() * 0.3;
        double sz = 0.86 + rnd.nextDouble() * 0.3;
        MeshBuilder b = new MeshBuilder();
        int[] ids = new int[verts.size()];
        for (int i = 0; i < verts.size(); i++) {
            double[] v = verts.get(i);
            double r = radius * bump.get(i);
            ids[i] = b.vertex(v[0] * r * sx, v[1] * r * sy, v[2] * r * sz);
        }
        for (int[] face : faces) {
            b.tri(ids[face[0]], ids[face[1]], ids[face[2]], 0, 0, 0);
        }
        return b.build(false);
    }

    private static int mid(int a, int b, List<double[]> verts, List<Double> bump, Map<Long, Integer> cache,
                           Random rnd, int level) {
        long key = ((long) Math.min(a, b) << 32) | Math.max(a, b);
        Integer found = cache.get(key);
        if (found != null) {
            return found;
        }
        double[] va = verts.get(a);
        double[] vb = verts.get(b);
        verts.add(normalize(new double[] {va[0] + vb[0], va[1] + vb[1], va[2] + vb[2]}));
        double amp = 0.16 / (level + 1);
        bump.add((bump.get(a) + bump.get(b)) / 2 + (rnd.nextDouble() - 0.5) * amp);
        cache.put(key, verts.size() - 1);
        return verts.size() - 1;
    }

    private static double[] normalize(double[] v) {
        double n = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return new double[] {v[0] / n, v[1] / n, v[2] / n};
    }
}
