package com.esatic.neondrift.client.render;

import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.physics.WorldWrap;
import java.util.Random;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** Fond d'étoiles en parallaxe sur 3 couches : les plus proches bougent le plus vite. */
public class StarField {

    private static final int[] COUNTS = {140, 80, 40};
    private static final double[] PARALLAX = {0.03, 0.08, 0.16};
    private static final double[] SIZES = {1.0, 1.6, 2.4};
    private static final double[] ALPHA = {0.45, 0.7, 0.95};

    private final double[][] sx = new double[3][];
    private final double[][] sy = new double[3][];
    private final double[][] phase = new double[3][];
    private double time;

    public StarField(long seed) {
        Random r = new Random(seed);
        for (int l = 0; l < 3; l++) {
            sx[l] = new double[COUNTS[l]];
            sy[l] = new double[COUNTS[l]];
            phase[l] = new double[COUNTS[l]];
            for (int i = 0; i < COUNTS[l]; i++) {
                sx[l][i] = r.nextDouble() * GameConstants.WORLD_WIDTH;
                sy[l][i] = r.nextDouble() * GameConstants.WORLD_HEIGHT;
                phase[l][i] = r.nextDouble() * Math.PI * 2;
            }
        }
    }

    /** Fait défiler les étoiles à l'opposé de la vitesse de la caméra/vaisseau, avec une dérive lente. */
    public void update(double dt, double camVx, double camVy) {
        time += dt;
        for (int l = 0; l < 3; l++) {
            double dx = (-camVx - 12) * PARALLAX[l] * dt;
            double dy = -camVy * PARALLAX[l] * dt;
            for (int i = 0; i < COUNTS[l]; i++) {
                sx[l][i] = WorldWrap.wrap(sx[l][i] + dx, GameConstants.WORLD_WIDTH);
                sy[l][i] = WorldWrap.wrap(sy[l][i] + dy, GameConstants.WORLD_HEIGHT);
            }
        }
    }

    public void render(GraphicsContext gc) {
        gc.setFill(Color.WHITE);
        for (int l = 0; l < 3; l++) {
            double s = SIZES[l];
            for (int i = 0; i < COUNTS[l]; i++) {
                double twinkle = 0.75 + 0.25 * Math.sin(time * 2.0 + phase[l][i]);
                gc.setGlobalAlpha(ALPHA[l] * twinkle);
                gc.fillRect(sx[l][i], sy[l][i], s, s);
            }
        }
        gc.setGlobalAlpha(1);
    }
}
