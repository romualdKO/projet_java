package com.esatic.neondrift.client.render;

import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.physics.WorldWrap;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.paint.Color;

/** Système de particules à pool fixe (aucune allocation par frame), rendu en additif pour l'effet lumineux. */
public class ParticleSystem {

    private static final int MAX = 3000;

    private final double[] x = new double[MAX];
    private final double[] y = new double[MAX];
    private final double[] vx = new double[MAX];
    private final double[] vy = new double[MAX];
    private final double[] life = new double[MAX];
    private final double[] maxLife = new double[MAX];
    private final double[] size = new double[MAX];
    private final Color[] color = new Color[MAX];
    private int count;

    public void emit(double px, double py, double pvx, double pvy, double lifetime, double sz, Color c) {
        if (count >= MAX) {
            return;
        }
        int i = count++;
        x[i] = px;
        y[i] = py;
        vx[i] = pvx;
        vy[i] = pvy;
        life[i] = lifetime;
        maxLife[i] = lifetime;
        size[i] = sz;
        color[i] = c;
    }

    public void update(double dt) {
        for (int i = 0; i < count; ) {
            life[i] -= dt;
            if (life[i] <= 0) { // suppression par échange avec le dernier
                int last = --count;
                x[i] = x[last];
                y[i] = y[last];
                vx[i] = vx[last];
                vy[i] = vy[last];
                life[i] = life[last];
                maxLife[i] = maxLife[last];
                size[i] = size[last];
                color[i] = color[last];
                continue;
            }
            x[i] = WorldWrap.wrap(x[i] + vx[i] * dt, GameConstants.WORLD_WIDTH);
            y[i] = WorldWrap.wrap(y[i] + vy[i] * dt, GameConstants.WORLD_HEIGHT);
            i++;
        }
    }

    public void render(GraphicsContext gc) {
        gc.setGlobalBlendMode(BlendMode.ADD);
        for (int i = 0; i < count; i++) {
            double t = life[i] / maxLife[i]; // 1 -> 0
            double s = size[i] * (0.4 + 0.6 * t);
            gc.setGlobalAlpha(t * t);
            gc.setFill(color[i]);
            gc.fillOval(x[i] - s, y[i] - s, s * 2, s * 2);
        }
        gc.setGlobalAlpha(1);
        gc.setGlobalBlendMode(BlendMode.SRC_OVER);
    }

    /** Rendu en perspective : chaque particule est projetée par la caméra 3D (taille selon la distance). */
    public void renderProjected(GraphicsContext gc, com.esatic.neondrift.client.render3d.ViewMath view) {
        double[] o = new double[3];
        gc.setGlobalBlendMode(BlendMode.ADD);
        for (int i = 0; i < count; i++) {
            if (!view.project(x[i], y[i], 6, o)) {
                continue;
            }
            double t = life[i] / maxLife[i];
            double s = size[i] * (0.4 + 0.6 * t) * o[2];
            gc.setGlobalAlpha(t * t);
            gc.setFill(color[i]);
            gc.fillOval(o[0] - s, o[1] - s, s * 2, s * 2);
        }
        gc.setGlobalAlpha(1);
        gc.setGlobalBlendMode(BlendMode.SRC_OVER);
    }

    public int count() {
        return count;
    }
}
