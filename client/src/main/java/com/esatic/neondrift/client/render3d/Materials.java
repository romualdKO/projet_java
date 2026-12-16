package com.esatic.neondrift.client.render3d;

import java.util.HashMap;
import java.util.Map;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;

/** Fabrique de matériaux Phong (mis en cache) : métal, verre, émissif néon, roche. */
final class Materials {

    private static final Map<Color, PhongMaterial> EMISSIVE = new HashMap<>();
    private static final Map<Color, Image> SOLID = new HashMap<>();

    private Materials() { }

    /** Image unie 2x2, utilisée comme carte d'auto-illumination. */
    static Image solid(Color c) {
        return SOLID.computeIfAbsent(c, col -> {
            WritableImage img = new WritableImage(2, 2);
            for (int x = 0; x < 2; x++) {
                for (int y = 0; y < 2; y++) {
                    img.getPixelWriter().setColor(x, y, col);
                }
            }
            return img;
        });
    }

    /** Surface qui « brille » indépendamment de l'éclairage. */
    static PhongMaterial emissive(Color c) {
        return EMISSIVE.computeIfAbsent(c, col -> {
            PhongMaterial m = new PhongMaterial(col);
            m.setSelfIlluminationMap(solid(col));
            m.setSpecularColor(Color.BLACK);
            return m;
        });
    }

    static PhongMaterial metal(Color diffuse) {
        PhongMaterial m = new PhongMaterial(diffuse);
        m.setSpecularColor(Color.web("#d6ecff"));
        m.setSpecularPower(36);
        return m;
    }

    static PhongMaterial glass() {
        PhongMaterial m = new PhongMaterial(Color.web("#1d9fd8"));
        m.setSpecularColor(Color.WHITE);
        m.setSpecularPower(90);
        m.setSelfIlluminationMap(solid(Color.web("#0b5f86")));
        return m;
    }

    /** Roche sombre teintée de la couleur de sa taille (jaune, magenta, orange) pour rester lisible. */
    static PhongMaterial rock(Color tint) {
        PhongMaterial m = new PhongMaterial(tint.interpolate(Color.web("#2b2733"), 0.62));
        m.setSpecularColor(tint.interpolate(Color.WHITE, 0.5));
        m.setSpecularPower(14);
        m.setSelfIlluminationMap(solid(tint.deriveColor(0, 1, 0.22, 1)));
        return m;
    }
}
