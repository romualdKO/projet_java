package com.esatic.neondrift.client.render3d;

import com.esatic.neondrift.client.render.Effects;
import com.esatic.neondrift.client.render.Nebula;
import com.esatic.neondrift.client.render.Palette;
import com.esatic.neondrift.client.render.StarField;
import com.esatic.neondrift.client.view.GameView;
import com.esatic.neondrift.client.view.RenderState;
import com.esatic.neondrift.client.view.ShipView;
import com.esatic.neondrift.common.GameConstants;
import java.util.concurrent.ThreadLocalRandom;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;

/**
 * Assemble les trois couches de l'écran de jeu : fond 2D (nébuleuse + étoiles), scène 3D (SubScene),
 * puis calque 2D (particules projetées, flash, HUD).
 */
public class GameRenderer {

    private final StackPane root;
    private final Canvas bg = new Canvas();
    private final Canvas overlay = new Canvas();
    private final Camera3D camera = new Camera3D();
    private final Scene3D scene3d = new Scene3D(camera);
    private final Nebula nebula = new Nebula();
    private final StarField stars = new StarField(42);
    private final Hud hud = new Hud();
    private final Effects effects;
    private double exhaustCarry;

    public GameRenderer(Effects effects) {
        this.effects = effects;
        bg.setMouseTransparent(true);
        overlay.setMouseTransparent(true);
        root = new StackPane(bg, scene3d.subScene(), overlay);
        root.setStyle("-fx-background-color: #02030a;");
        for (Canvas c : new Canvas[] {bg, overlay}) {
            c.widthProperty().bind(root.widthProperty());
            c.heightProperty().bind(root.heightProperty());
        }
        scene3d.subScene().widthProperty().bind(root.widthProperty());
        scene3d.subScene().heightProperty().bind(root.heightProperty());
    }

    public StackPane root() {
        return root;
    }

    public Camera3D camera() {
        return camera;
    }

    public void render(GameView game, double frameDt, double fps, boolean showHud) {
        double w = root.getWidth();
        double h = root.getHeight();
        if (w < 2 || h < 2) {
            return;
        }
        RenderState st = game.state();
        camera.setViewport(w, h);

        ShipView me = st.local();
        stars.update(frameDt, me != null ? me.vx() : 0, me != null ? me.vy() : 0);
        emitExhaust(st, frameDt);
        effects.update(frameDt);

        camera.update(st, frameDt, effects.shake());
        scene3d.sync(st, frameDt);

        drawBackground(bg.getGraphicsContext2D(), w, h);

        GraphicsContext gc = overlay.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);
        effects.renderProjected(gc, camera.view());
        if (effects.flash() > 0) {
            gc.setGlobalBlendMode(BlendMode.ADD);
            gc.setGlobalAlpha(Math.min(1, effects.flash()) * 0.45);
            gc.setFill(Color.web("#aefaff"));
            gc.fillRect(0, 0, w, h);
            gc.setGlobalAlpha(1);
            gc.setGlobalBlendMode(BlendMode.SRC_OVER);
        }
        if (showHud) {
            hud.draw(gc, w, h, st, game.isGameOver(), camera.isChase(), fps, game.statusLine(), game.objective(),
                    game.objectiveProgress());
        }
    }

    private void drawBackground(GraphicsContext gc, double w, double h) {
        gc.setFill(Color.web("#02030a"));
        gc.fillRect(0, 0, w, h);
        double scale = Math.max(w / GameConstants.WORLD_WIDTH, h / GameConstants.WORLD_HEIGHT);
        gc.save();
        gc.translate((w - GameConstants.WORLD_WIDTH * scale) / 2, (h - GameConstants.WORLD_HEIGHT * scale) / 2);
        gc.scale(scale, scale);
        nebula.render(gc);
        stars.render(gc);
        // soleil lointain : halo chaud en haut à gauche
        var glow = new javafx.scene.paint.RadialGradient(0, 0, 330, 120, 520, false,
                javafx.scene.paint.CycleMethod.NO_CYCLE,
                new javafx.scene.paint.Stop(0, Color.web("#fff4d0", 0.55)),
                new javafx.scene.paint.Stop(0.15, Color.web("#ffb050", 0.18)),
                new javafx.scene.paint.Stop(1, Color.TRANSPARENT));
        gc.setFill(glow);
        gc.fillRect(0, 0, GameConstants.WORLD_WIDTH, GameConstants.WORLD_HEIGHT);
        gc.restore();
    }

    /** Particules de poussée aux deux réacteurs de chaque vaisseau qui accélère. */
    private void emitExhaust(RenderState st, double dt) {
        exhaustCarry += dt * 110;
        int n = (int) exhaustCarry;
        exhaustCarry -= n;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (ShipView s : st.ships()) {
            if (!s.alive() || !s.thrusting()) {
                continue;
            }
            Color c = Palette.player(s.color());
            for (int i = 0; i < n; i++) {
                double side = r.nextBoolean() ? 1 : -1;
                double back = s.angle() + Math.PI + (r.nextDouble() - 0.5) * 0.4;
                double speed = 140 + r.nextDouble() * 200;
                double ox = -Math.cos(s.angle()) * 38 - Math.sin(s.angle()) * 10 * side;
                double oy = -Math.sin(s.angle()) * 38 + Math.cos(s.angle()) * 10 * side;
                effects.particles().emit(s.x() + ox, s.y() + oy,
                        s.vx() * 0.4 + Math.cos(back) * speed, s.vy() * 0.4 + Math.sin(back) * speed,
                        0.3 + r.nextDouble() * 0.35, 2.5 + r.nextDouble() * 2.5,
                        r.nextInt(3) == 0 ? Color.WHITE : c);
            }
        }
    }
}
