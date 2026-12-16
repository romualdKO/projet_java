package com.esatic.neondrift.client.render3d;

import com.esatic.neondrift.client.view.ShipView;
import com.esatic.neondrift.common.physics.WorldWrap;
import java.util.concurrent.ThreadLocalRandom;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Box;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;

/**
 * Vaisseau chasseur 3D construit en code : fuselage loftée, ailes en flèche, dérives, deux réacteurs avec flammes
 * animées, cockpit vitré, canons et feux de navigation. Repère local : nez vers +X, dessus vers -Y, ailes le long de Z.
 */
final class ShipNode {

    private static final double MODEL_SCALE = 1.35;

    private final Group root = new Group();
    private final Translate pos = new Translate();
    private final Rotate yaw = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate bank = new Rotate(0, Rotate.X_AXIS);
    private final Scale flameL = new Scale(0.01, 2.2, 2.2);
    private final Scale flameR = new Scale(0.01, 2.2, 2.2);
    private double lastAngle;
    private boolean initialized;
    private double bankDeg;

    ShipNode(Color accent) {
        Group body = build(accent);
        body.getTransforms().setAll(bank, new Scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE));
        root.getChildren().add(body);
        root.getTransforms().setAll(pos, yaw);
    }

    Group node() {
        return root;
    }

    void update(ShipView v, double dt) {
        boolean blinkOff = v.invulnerable() > 0 && ((int) (v.invulnerable() * 10)) % 2 == 0;
        root.setVisible(v.alive() && !blinkOff);
        pos.setX(v.x());
        pos.setY(0);
        pos.setZ(-v.y());
        yaw.setAngle(Math.toDegrees(v.angle()));

        // inclinaison dans les virages (proportionnelle à la vitesse angulaire, lissée)
        if (initialized && dt > 1e-4) {
            double angVel = WorldWrap.shortestDelta(lastAngle, v.angle(), 2 * Math.PI) / dt;
            double target = Math.max(-38, Math.min(38, Math.toDegrees(angVel) * 0.16));
            bankDeg += (target - bankDeg) * Math.min(1, dt * 9);
        }
        lastAngle = v.angle();
        initialized = true;
        bank.setAngle(bankDeg);

        double len = v.thrusting() ? 9 + ThreadLocalRandom.current().nextDouble() * 6 : 0.01;
        double rad = v.thrusting() ? 2.4 + ThreadLocalRandom.current().nextDouble() * 0.6 : 0.01;
        flameL.setX(len);
        flameL.setY(rad);
        flameL.setZ(rad);
        flameR.setX(len);
        flameR.setY(rad);
        flameR.setZ(rad);
    }

    // ------------------------------------------------------------------ modèle

    private Group build(Color accent) {
        Group g = new Group();
        Color hull = Color.web("#8d9bb8");
        Color dark = Color.web("#3d4560");

        // fuselage : stations {x, demi-largeur, demi-hauteur, décalage vertical}
        double[][] stations = {
            {-24, 5.5, 4.5, 0}, {-17, 8.5, 6.5, -0.5}, {-5, 10.5, 7.5, -1}, {9, 8.8, 6.3, -1.4},
            {21, 5.2, 4, -1.4}, {32, 2.2, 1.8, -1}, {38, 0.5, 0.5, -0.8}};
        g.getChildren().add(mesh(MeshBuilder.loft(stations, 12), Materials.metal(hull)));

        // ailes en flèche (polygones dans le plan XZ), légèrement plus fines que le fuselage
        double[][] wingR = {{14, 7}, {-4, 34}, {-17, 34}, {-19, 7}};
        double[][] wingL = {{14, -7}, {-19, -7}, {-17, -34}, {-4, -34}};
        g.getChildren().add(mesh(MeshBuilder.prism(wingR, -1.1, 1.1, MeshBuilder.Plane.XZ), Materials.metal(dark)));
        g.getChildren().add(mesh(MeshBuilder.prism(wingL, -1.1, 1.1, MeshBuilder.Plane.XZ), Materials.metal(dark)));

        // bandes lumineuses aux couleurs du joueur sur les ailes
        g.getChildren().add(accentBox(accent, -4, -1.45, 21, 15, 0.5, 2.2, -14));
        g.getChildren().add(accentBox(accent, -4, -1.45, -21, 15, 0.5, 2.2, 14));

        // dérives verticales (polygones dans le plan XY)
        double[][] fin = {{-6, -4}, {-16, -17}, {-22, -17}, {-21, -3}};
        g.getChildren().add(mesh(MeshBuilder.prism(fin, 6, 7.6, MeshBuilder.Plane.XY), Materials.metal(dark)));
        g.getChildren().add(mesh(MeshBuilder.prism(fin, -7.6, -6, MeshBuilder.Plane.XY), Materials.metal(dark)));
        g.getChildren().add(accentBox(accent, -19, -17, 6.8, 5, 0.9, 1.7, 0));
        g.getChildren().add(accentBox(accent, -19, -17, -6.8, 5, 0.9, 1.7, 0));

        // cockpit
        Sphere canopy = new Sphere(1, 20);
        canopy.setMaterial(Materials.glass());
        canopy.getTransforms().setAll(new Translate(10, -6.4, 0), new Scale(9.5, 3.8, 4.4));
        g.getChildren().add(canopy);

        // canons sous le nez
        for (int s = -1; s <= 1; s += 2) {
            Cylinder gun = new Cylinder(0.9, 16, 8);
            gun.setMaterial(Materials.metal(Color.web("#262b3c")));
            gun.getTransforms().setAll(new Translate(24, 2.6, s * 5.2), new Rotate(90, Rotate.Z_AXIS));
            g.getChildren().add(gun);
        }

        // réacteurs, tuyères et flammes
        for (int s = -1; s <= 1; s += 2) {
            Cylinder nacelle = new Cylinder(4.3, 15, 14);
            nacelle.setMaterial(Materials.metal(Color.web("#59627d")));
            nacelle.getTransforms().setAll(new Translate(-20, 1.2, s * 7.4), new Rotate(90, Rotate.Z_AXIS));
            g.getChildren().add(nacelle);

            Cylinder nozzle = new Cylinder(3.4, 1.2, 14);
            nozzle.setMaterial(Materials.emissive(accent.interpolate(Color.WHITE, 0.35)));
            nozzle.getTransforms().setAll(new Translate(-27.7, 1.2, s * 7.4), new Rotate(90, Rotate.Z_AXIS));
            g.getChildren().add(nozzle);

            Sphere flame = new Sphere(1, 14);
            flame.setMaterial(Materials.emissive(accent.interpolate(Color.WHITE, 0.55)));
            flame.setTranslateX(-1);
            Group flameGroup = new Group(flame);
            flameGroup.getTransforms().setAll(new Translate(-28.3, 1.2, s * 7.4), s < 0 ? flameL : flameR);
            g.getChildren().add(flameGroup);
        }

        // feux de navigation en bout d'aile
        g.getChildren().add(light(Color.web("#ff2d4d"), -12, -1.2, -34));
        g.getChildren().add(light(Color.web("#2dff7a"), -12, -1.2, 34));
        return g;
    }

    private static MeshView mesh(javafx.scene.shape.TriangleMesh m, javafx.scene.paint.PhongMaterial mat) {
        MeshView v = new MeshView(m);
        v.setMaterial(mat);
        return v;
    }

    /** Boîte émissive posée à (x,y,z), pivotée de {@code yawDeg} autour de Y (pour suivre le balayage d'aile). */
    private static Box accentBox(Color c, double x, double y, double z, double lx, double ly, double lz, double yawDeg) {
        Box b = new Box(lx, ly, lz);
        b.setMaterial(Materials.emissive(c));
        b.getTransforms().setAll(new Translate(x, y, z), new Rotate(yawDeg, Rotate.Y_AXIS));
        return b;
    }

    private static Sphere light(Color c, double x, double y, double z) {
        Sphere s = new Sphere(1.3, 8);
        s.setMaterial(Materials.emissive(c));
        s.setTranslateX(x);
        s.setTranslateY(y);
        s.setTranslateZ(z);
        return s;
    }
}
