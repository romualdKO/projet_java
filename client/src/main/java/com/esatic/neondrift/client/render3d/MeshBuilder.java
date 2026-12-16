package com.esatic.neondrift.client.render3d;

import java.util.ArrayList;
import java.util.List;
import javafx.scene.shape.TriangleMesh;

/**
 * Constructeur de maillages triangulaires. Chaque triangle est orienté automatiquement « vers l'extérieur »
 * à partir d'un point de référence situé à l'intérieur du volume, ce qui évite les erreurs de sens d'enroulement.
 */
final class MeshBuilder {

    /** Sens du produit vectoriel qu'attend JavaFX pour une face « avant » (réglé empiriquement). */
    static final boolean OUTWARD_IS_POSITIVE = true;

    /** Plan dans lequel le polygone d'un prisme est défini. */
    enum Plane { XZ, XY }

    private final List<float[]> points = new ArrayList<>();
    private final List<int[]> faces = new ArrayList<>();

    int vertex(double x, double y, double z) {
        points.add(new float[] {(float) x, (float) y, (float) z});
        return points.size() - 1;
    }

    void tri(int a, int b, int c, double rx, double ry, double rz) {
        float[] pa = points.get(a);
        float[] pb = points.get(b);
        float[] pc = points.get(c);
        double ux = pb[0] - pa[0];
        double uy = pb[1] - pa[1];
        double uz = pb[2] - pa[2];
        double vx = pc[0] - pa[0];
        double vy = pc[1] - pa[1];
        double vz = pc[2] - pa[2];
        double nx = uy * vz - uz * vy;
        double ny = uz * vx - ux * vz;
        double nz = ux * vy - uy * vx;
        double cx = (pa[0] + pb[0] + pc[0]) / 3 - rx;
        double cy = (pa[1] + pb[1] + pc[1]) / 3 - ry;
        double cz = (pa[2] + pb[2] + pc[2]) / 3 - rz;
        double d = nx * cx + ny * cy + nz * cz;
        boolean keep = (d > 0) == OUTWARD_IS_POSITIVE;
        faces.add(keep ? new int[] {a, b, c} : new int[] {a, c, b});
    }

    void quad(int a, int b, int c, int d, double rx, double ry, double rz) {
        tri(a, b, c, rx, ry, rz);
        tri(a, c, d, rx, ry, rz);
    }

    TriangleMesh build(boolean smooth) {
        TriangleMesh mesh = new TriangleMesh();
        mesh.getTexCoords().addAll(0, 0);
        for (float[] p : points) {
            mesh.getPoints().addAll(p[0], p[1], p[2]);
        }
        for (int[] f : faces) {
            mesh.getFaces().addAll(f[0], 0, f[1], 0, f[2], 0);
            if (smooth) {
                mesh.getFaceSmoothingGroups().addAll(1);
            }
        }
        return mesh;
    }

    /**
     * Fuselage « loftée » le long de l'axe X. Chaque station : {x, demi-largeur (z), demi-hauteur (y), décalage y}.
     */
    static TriangleMesh loft(double[][] stations, int sides) {
        MeshBuilder b = new MeshBuilder();
        int n = stations.length;
        int[][] ring = new int[n][sides];
        double midX = (stations[0][0] + stations[n - 1][0]) / 2;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < sides; j++) {
                double phi = 2 * Math.PI * j / sides;
                ring[i][j] = b.vertex(stations[i][0], stations[i][3] + stations[i][2] * Math.sin(phi),
                        stations[i][1] * Math.cos(phi));
            }
        }
        for (int i = 0; i < n - 1; i++) {
            double rx = (stations[i][0] + stations[i + 1][0]) / 2;
            double ry = (stations[i][3] + stations[i + 1][3]) / 2;
            for (int j = 0; j < sides; j++) {
                int k = (j + 1) % sides;
                b.quad(ring[i][j], ring[i][k], ring[i + 1][k], ring[i + 1][j], rx, ry, 0);
            }
        }
        int tail = b.vertex(stations[0][0], stations[0][3], 0);
        int nose = b.vertex(stations[n - 1][0], stations[n - 1][3], 0);
        for (int j = 0; j < sides; j++) {
            int k = (j + 1) % sides;
            b.tri(tail, ring[0][j], ring[0][k], midX, stations[0][3], 0);
            b.tri(nose, ring[n - 1][j], ring[n - 1][k], midX, stations[0][3], 0);
        }
        return b.build(true);
    }

    /** Prisme convexe : polygone 2D (u, v) extrudé entre w0 et w1. */
    static TriangleMesh prism(double[][] poly, double w0, double w1, Plane plane) {
        MeshBuilder b = new MeshBuilder();
        int n = poly.length;
        int[] lo = new int[n];
        int[] hi = new int[n];
        double cu = 0;
        double cv = 0;
        for (double[] p : poly) {
            cu += p[0] / n;
            cv += p[1] / n;
        }
        for (int i = 0; i < n; i++) {
            lo[i] = plane == Plane.XZ
                    ? b.vertex(poly[i][0], w0, poly[i][1]) : b.vertex(poly[i][0], poly[i][1], w0);
            hi[i] = plane == Plane.XZ
                    ? b.vertex(poly[i][0], w1, poly[i][1]) : b.vertex(poly[i][0], poly[i][1], w1);
        }
        double wm = (w0 + w1) / 2;
        double rx = cu;
        double ry = plane == Plane.XZ ? wm : cv;
        double rz = plane == Plane.XZ ? cv : wm;
        for (int i = 1; i < n - 1; i++) {
            b.tri(lo[0], lo[i], lo[i + 1], rx, ry, rz);
            b.tri(hi[0], hi[i], hi[i + 1], rx, ry, rz);
        }
        for (int i = 0; i < n; i++) {
            int k = (i + 1) % n;
            b.quad(lo[i], lo[k], hi[k], hi[i], rx, ry, rz);
        }
        return b.build(false);
    }
}
