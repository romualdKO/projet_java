package com.esatic.neondrift.client.render3d;

import javafx.scene.Group;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

/**
 * Planète procédurale sur laquelle le champ de jeu « survole » : océans, continents, reliefs violets, calottes
 * polaires et nuages (bruit fractal en 3D, donc sans couture), entourée d'une fine atmosphère lumineuse.
 */
final class Planet {

    private final Sphere body;
    private final Sphere atmosphere;
    private final Rotate spin = new Rotate(0, Rotate.Y_AXIS);
    private double angle;

    Planet(double cx, double cy, double cz, double radius, long seed) {
        body = new Sphere(radius, 110);
        PhongMaterial m = new PhongMaterial();
        m.setDiffuseMap(texture(1024, 512, seed));
        m.setSpecularColor(Color.web("#2a3a58"));
        m.setSpecularPower(28);
        body.setMaterial(m);
        body.getTransforms().setAll(new Translate(cx, cy, cz), new Rotate(18, Rotate.Z_AXIS), spin);

        atmosphere = new Sphere(radius * 1.035, 70);
        PhongMaterial a = new PhongMaterial(Color.color(0.2, 0.5, 1.0, 0.10));
        a.setSpecularColor(Color.TRANSPARENT);
        atmosphere.setMaterial(a);
        atmosphere.getTransforms().setAll(new Translate(cx, cy, cz));
    }

    Sphere body() {
        return body;
    }

    /** À ajouter en dernier dans la scène (transparence). */
    Sphere atmosphere() {
        return atmosphere;
    }

    void update(double dt) {
        angle += dt * 1.6; // degrés par seconde : rotation très lente
        spin.setAngle(angle);
    }

    // ------------------------------------------------------------------ texture procédurale

    private static WritableImage texture(int w, int h, long seed) {
        WritableImage img = new WritableImage(w, h);
        var pw = img.getPixelWriter();
        for (int y = 0; y < h; y++) {
            double lat = (0.5 - (y + 0.5) / h) * Math.PI;
            double cl = Math.cos(lat);
            double dy = Math.sin(lat);
            for (int x = 0; x < w; x++) {
                double lon = (x + 0.5) / w * 2 * Math.PI;
                double dx = cl * Math.cos(lon);
                double dz = cl * Math.sin(lon);
                double elevation = fbm(dx * 2.1 + 3, dy * 2.1, dz * 2.1, 5, seed);
                double clouds = fbm(dx * 3.6 + 11, dy * 3.6 + 5, dz * 3.6, 4, seed + 77);
                double polar = Math.abs(dy);
                pw.setColor(x, y, shade(elevation, clouds, polar));
            }
        }
        return img;
    }

    private static Color shade(double e, double clouds, double polar) {
        Color c;
        if (e < 0.50) { // océan : du bleu profond au turquoise près des côtes
            double t = Math.max(0, Math.min(1, (e - 0.25) / 0.25));
            c = Color.web("#07123f").interpolate(Color.web("#1470c8"), t);
        } else if (e < 0.53) {
            c = Color.web("#d9c98a"); // plage
        } else if (e < 0.66) {
            double t = (e - 0.53) / 0.13;
            c = Color.web("#1d8f6c").interpolate(Color.web("#2d5f3a"), t);
        } else {
            double t = Math.min(1, (e - 0.66) / 0.18);
            c = Color.web("#6b4aa8").interpolate(Color.web("#e8e4f4"), t); // reliefs violets puis neige
        }
        if (polar > 0.82 || polar > 0.7 && e > 0.58) {
            c = c.interpolate(Color.web("#f4f8ff"), Math.min(1, (polar - 0.7) * 5));
        }
        double cloud = Math.max(0, (clouds - 0.56) * 3.2);
        return c.interpolate(Color.web("#cfd8e8"), Math.min(0.8, cloud)).deriveColor(0, 1, 0.42, 1);
    }

    // ------------------------------------------------------------------ bruit

    private static double fbm(double x, double y, double z, int octaves, long seed) {
        double sum = 0;
        double amp = 0.5;
        double norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise(x, y, z, seed + i * 131L);
            norm += amp;
            x *= 2.03;
            y *= 2.03;
            z *= 2.03;
            amp *= 0.5;
        }
        return sum / norm;
    }

    /** Bruit de valeur 3D, interpolation lissée (résultat dans [0, 1]). */
    private static double noise(double x, double y, double z, long seed) {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        int zi = (int) Math.floor(z);
        double fx = smooth(x - xi);
        double fy = smooth(y - yi);
        double fz = smooth(z - zi);
        double x00 = lerp(hash(xi, yi, zi, seed), hash(xi + 1, yi, zi, seed), fx);
        double x10 = lerp(hash(xi, yi + 1, zi, seed), hash(xi + 1, yi + 1, zi, seed), fx);
        double x01 = lerp(hash(xi, yi, zi + 1, seed), hash(xi + 1, yi, zi + 1, seed), fx);
        double x11 = lerp(hash(xi, yi + 1, zi + 1, seed), hash(xi + 1, yi + 1, zi + 1, seed), fx);
        return lerp(lerp(x00, x10, fy), lerp(x01, x11, fy), fz);
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double hash(int x, int y, int z, long seed) {
        long h = seed * 0x9E3779B97F4A7C15L + x * 0x85EBCA6BL + y * 0xC2B2AE35L + z * 0x27D4EB2FL;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }

    /** Conteneur pratique pour ajouter le corps de la planète à la scène. */
    Group asGroup() {
        return new Group(body);
    }
}
