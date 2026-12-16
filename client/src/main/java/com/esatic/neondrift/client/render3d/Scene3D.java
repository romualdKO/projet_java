package com.esatic.neondrift.client.render3d;

import com.esatic.neondrift.client.render.Palette;
import com.esatic.neondrift.client.view.AsteroidView;
import com.esatic.neondrift.client.view.BulletView;
import com.esatic.neondrift.client.view.RenderState;
import com.esatic.neondrift.client.view.ShipView;
import com.esatic.neondrift.common.GameConstants;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.effect.Bloom;
import javafx.scene.paint.Color;
import javafx.scene.shape.Box;
import javafx.scene.shape.MeshView;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

/** Scène 3D : éclairage, sol en grille néon, et nœuds de vaisseaux / rochers / balles synchronisés avec l'état. */
public class Scene3D {

    /** Rocher : nœud + transformations animées. */
    private static final class RockNode {
        final MeshView view;
        final Translate pos = new Translate();
        final Rotate spin = new Rotate(0, Rotate.Y_AXIS);

        RockNode(MeshView view, double tiltDeg, double tiltAxisZ) {
            this.view = view;
            Rotate tilt = new Rotate(tiltDeg, new javafx.geometry.Point3D(1, 0, tiltAxisZ));
            view.getTransforms().setAll(pos, tilt, spin);
        }
    }

    /** Balle : fuseau lumineux orienté selon sa vitesse. */
    private static final class BulletNode {
        final Group group = new Group();
        final Translate pos = new Translate();
        final Rotate yaw = new Rotate(0, Rotate.Y_AXIS);

        BulletNode() {
            Box core = new Box(24, 3.2, 3.2);
            core.setMaterial(Materials.emissive(Palette.BULLET));
            Box halo = new Box(30, 6.5, 6.5);
            halo.setMaterial(Materials.emissive(Palette.BULLET.deriveColor(0, 1, 0.55, 1)));
            group.getChildren().addAll(halo, core);
            group.getTransforms().setAll(pos, yaw);
        }
    }

    private final SubScene sub;
    private final Group dynamic = new Group();
    private final Map<Integer, ShipNode> ships = new HashMap<>();
    private final Map<Integer, RockNode> rocks = new HashMap<>();
    private final Map<Integer, BulletNode> bullets = new HashMap<>();
    private final Set<Integer> seen = new HashSet<>();
    private final Planet planet = new Planet(GameConstants.WORLD_WIDTH * 0.62, 1750,
            -GameConstants.WORLD_HEIGHT / 2 - 150, 1250, 20240);

    public Scene3D(Camera3D camera) {
        Group root = new Group();
        root.getChildren().add(planet.body());
        Group floor = buildFloor();
        root.getChildren().add(floor);
        root.getChildren().add(dynamic);
        root.getChildren().add(planet.atmosphere());

        AmbientLight ambient = new AmbientLight(Color.rgb(58, 64, 96));
        PointLight key = new PointLight(Color.rgb(205, 200, 195));
        key.setTranslateX(GameConstants.WORLD_WIDTH * 0.3);
        key.setTranslateY(-1500);
        key.setTranslateZ(-GameConstants.WORLD_HEIGHT * 0.2);
        PointLight fill = new PointLight(Color.rgb(95, 55, 200));
        fill.setTranslateX(GameConstants.WORLD_WIDTH * 0.95);
        fill.setTranslateY(-700);
        fill.setTranslateZ(-GameConstants.WORLD_HEIGHT * 0.9);
        PointLight rim = new PointLight(Color.rgb(0, 140, 190));
        rim.setTranslateX(-100);
        rim.setTranslateY(-600);
        rim.setTranslateZ(-GameConstants.WORLD_HEIGHT * 0.1);
        // les lumières du terrain n'éclairent pas la planète : elle a son propre « soleil » rasant
        for (PointLight l : new PointLight[] {key, fill, rim}) {
            l.getScope().addAll(floor, dynamic);
        }
        PointLight sun = new PointLight(Color.rgb(255, 240, 215));
        sun.setTranslateX(-3200);
        sun.setTranslateY(-900);
        sun.setTranslateZ(-GameConstants.WORLD_HEIGHT / 2 + 600);
        sun.getScope().add(planet.body());
        root.getChildren().addAll(ambient, key, fill, rim, sun);

        sub = new SubScene(root, 1280, 720, true, SceneAntialiasing.BALANCED);
        sub.setFill(Color.TRANSPARENT);
        sub.setCamera(camera.node());
        sub.setEffect(new Bloom(0.9));
    }

    public SubScene subScene() {
        return sub;
    }

    /** Grille néon et cadre lumineux du monde de jeu (repère visuel du « torique »). */
    private Group buildFloor() {
        Group g = new Group();
        double w = GameConstants.WORLD_WIDTH;
        double h = GameConstants.WORLD_HEIGHT;
        double y = 16;
        var grid = Materials.emissive(Color.web("#10233f"));
        var border = Materials.emissive(Color.web("#2b7fd6"));
        for (double x = 0; x <= w + 1; x += 120) {
            g.getChildren().add(line(x, y, -h / 2, 1.4, 0.6, h, grid));
        }
        for (double z = 0; z <= h + 1; z += 120) {
            g.getChildren().add(line(w / 2, y, -z, w, 0.6, 1.4, grid));
        }
        g.getChildren().add(line(w / 2, y - 0.2, 0, w, 1, 4, border));
        g.getChildren().add(line(w / 2, y - 0.2, -h, w, 1, 4, border));
        g.getChildren().add(line(0, y - 0.2, -h / 2, 4, 1, h, border));
        g.getChildren().add(line(w, y - 0.2, -h / 2, 4, 1, h, border));
        return g;
    }

    private static Box line(double x, double y, double z, double sx, double sy, double sz,
                            javafx.scene.paint.PhongMaterial m) {
        Box b = new Box(sx, sy, sz);
        b.setMaterial(m);
        b.setTranslateX(x);
        b.setTranslateY(y);
        b.setTranslateZ(z);
        return b;
    }

    /** Aligne les nœuds 3D sur l'état courant (création, mise à jour, suppression). */
    public void sync(RenderState st, double dt) {
        planet.update(dt);
        syncShips(st, dt);
        syncRocks(st);
        syncBullets(st);
    }

    private void syncShips(RenderState st, double dt) {
        seen.clear();
        for (ShipView v : st.ships()) {
            seen.add(v.id());
            ShipNode n = ships.get(v.id());
            if (n == null) {
                n = new ShipNode(Palette.player(v.color()));
                ships.put(v.id(), n);
                dynamic.getChildren().add(n.node());
            }
            n.update(v, dt);
        }
        removeMissing(ships.entrySet().iterator(), n -> dynamic.getChildren().remove(n.node()));
    }

    private void syncRocks(RenderState st) {
        seen.clear();
        for (AsteroidView a : st.asteroids()) {
            seen.add(a.id());
            RockNode n = rocks.get(a.id());
            if (n == null) {
                double radius = GameConstants.ASTEROID_RADII[a.size() - 1];
                MeshView mv = new MeshView(RockModel.create(a.id(), a.size(), radius));
                mv.setMaterial(Materials.rock(Palette.asteroid(a.size())));
                long h = a.id() * 2654435761L;
                n = new RockNode(mv, 12 + (h % 40), ((h >> 8) % 7 - 3) / 3.0);
                rocks.put(a.id(), n);
                dynamic.getChildren().add(mv);
            }
            n.pos.setX(a.x());
            n.pos.setZ(-a.y());
            n.spin.setAngle(Math.toDegrees(a.angle()));
        }
        removeMissing(rocks.entrySet().iterator(), n -> dynamic.getChildren().remove(n.view));
    }

    private void syncBullets(RenderState st) {
        seen.clear();
        for (BulletView b : st.bullets()) {
            seen.add(b.id());
            BulletNode n = bullets.get(b.id());
            if (n == null) {
                n = new BulletNode();
                bullets.put(b.id(), n);
                dynamic.getChildren().add(n.group);
            }
            n.pos.setX(b.x());
            n.pos.setZ(-b.y());
            n.yaw.setAngle(Math.toDegrees(Math.atan2(b.vy(), b.vx())));
        }
        removeMissing(bullets.entrySet().iterator(), n -> dynamic.getChildren().remove(n.group));
    }

    private <T> void removeMissing(Iterator<Map.Entry<Integer, T>> it, java.util.function.Consumer<T> onRemove) {
        while (it.hasNext()) {
            Map.Entry<Integer, T> e = it.next();
            if (!seen.contains(e.getKey())) {
                onRemove.accept(e.getValue());
                it.remove();
            }
        }
    }
}
