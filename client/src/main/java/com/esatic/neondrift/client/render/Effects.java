package com.esatic.neondrift.client.render;

import com.esatic.neondrift.client.audio.Sound;
import com.esatic.neondrift.common.model.Asteroid;
import com.esatic.neondrift.common.model.Ship;
import com.esatic.neondrift.common.sim.GameListener;
import java.util.Random;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.paint.Color;

/**
 * Effets visuels déclenchés par les événements du jeu (Observer) : particules, ondes de choc,
 * screen shake et flash de téléportation.
 */
public class Effects implements GameListener {

    private static final int MAX_RINGS = 24;
    private static final double RING_LIFE = 0.55;

    private final ParticleSystem particles = new ParticleSystem();
    private final Random rnd = new Random();
    private final double[] ringX = new double[MAX_RINGS];
    private final double[] ringY = new double[MAX_RINGS];
    private final double[] ringAge = new double[MAX_RINGS];
    private final double[] ringMax = new double[MAX_RINGS];
    private final Color[] ringColor = new Color[MAX_RINGS];
    private int rings;
    private double shake;
    private double flash;

    public ParticleSystem particles() {
        return particles;
    }

    /** Amplitude actuelle du tremblement d'écran, en pixels monde. */
    public double shake() {
        return shake;
    }

    /** Intensité du flash plein écran (0..1). */
    public double flash() {
        return flash;
    }

    public void update(double dt) {
        particles.update(dt);
        shake *= Math.exp(-dt * 8);
        if (shake < 0.05) {
            shake = 0;
        }
        flash = Math.max(0, flash - dt * 2.4);
        for (int i = 0; i < rings; ) {
            ringAge[i] += dt;
            if (ringAge[i] >= RING_LIFE) {
                int last = --rings;
                ringX[i] = ringX[last];
                ringY[i] = ringY[last];
                ringAge[i] = ringAge[last];
                ringMax[i] = ringMax[last];
                ringColor[i] = ringColor[last];
            } else {
                i++;
            }
        }
    }

    public void render(GraphicsContext gc) {
        particles.render(gc);
        gc.setGlobalBlendMode(BlendMode.ADD);
        for (int i = 0; i < rings; i++) {
            double t = ringAge[i] / RING_LIFE;
            double r = ringMax[i] * (1 - (1 - t) * (1 - t)); // ease-out
            gc.setGlobalAlpha((1 - t) * 0.8);
            gc.setStroke(ringColor[i]);
            gc.setLineWidth(4 * (1 - t) + 1);
            gc.strokeOval(ringX[i] - r, ringY[i] - r, r * 2, r * 2);
        }
        gc.setGlobalAlpha(1);
        gc.setGlobalBlendMode(BlendMode.SRC_OVER);
    }

    /** Particules et ondes de choc projetées en perspective sur l'écran. */
    public void renderProjected(GraphicsContext gc, com.esatic.neondrift.client.render3d.ViewMath view) {
        particles.renderProjected(gc, view);
        gc.setGlobalBlendMode(BlendMode.ADD);
        double[] o = new double[3];
        final int seg = 40;
        for (int i = 0; i < rings; i++) {
            double t = ringAge[i] / RING_LIFE;
            double r = ringMax[i] * (1 - (1 - t) * (1 - t));
            gc.setGlobalAlpha((1 - t) * 0.85);
            gc.setStroke(ringColor[i]);
            gc.setLineWidth(1 + 3.5 * (1 - t));
            gc.beginPath();
            boolean started = false;
            for (int k = 0; k <= seg; k++) {
                double a = k * 2 * Math.PI / seg;
                if (view.project(ringX[i] + Math.cos(a) * r, ringY[i] + Math.sin(a) * r, 4, o)) {
                    if (!started) {
                        gc.moveTo(o[0], o[1]);
                        started = true;
                    } else {
                        gc.lineTo(o[0], o[1]);
                    }
                }
            }
            gc.stroke();
        }
        gc.setGlobalAlpha(1);
        gc.setGlobalBlendMode(BlendMode.SRC_OVER);
    }

    // ------------------------------------------------------------------ événements

    @Override
    public void onShot(Ship ship) {
        Sound.get().shot();
        double cx = Math.cos(ship.angle);
        double cy = Math.sin(ship.angle);
        for (int i = 0; i < 3; i++) {
            double spread = (rnd.nextDouble() - 0.5) * 0.6;
            double sp = 120 + rnd.nextDouble() * 160;
            particles.emit(ship.x + cx * 24, ship.y + cy * 24,
                    ship.vx * 0.5 + Math.cos(ship.angle + spread) * sp,
                    ship.vy * 0.5 + Math.sin(ship.angle + spread) * sp,
                    0.15 + rnd.nextDouble() * 0.1, 2, Palette.BULLET);
        }
    }

    @Override
    public void onAsteroidExploded(Asteroid a, Ship destroyedBy) {
        Sound.get().asteroid(a.size());
        Color c = Palette.asteroid(a.size());
        burst(a.x, a.y, 10 + a.size() * 12, 60, 140 + a.size() * 90, 0.5 + a.size() * 0.15, 2 + a.size(), c,
                a.vx * 0.3, a.vy * 0.3);
        burst(a.x, a.y, 6 + a.size() * 3, 30, 120, 0.8, 1.5, Color.WHITE, a.vx * 0.3, a.vy * 0.3);
        addRing(a.x, a.y, a.radius() * 1.8, c);
        shake = Math.max(shake, a.size() * 2.5);
    }

    @Override
    public void onShipDestroyed(Ship ship) {
        Sound.get().shipDestroyed();
        burst(ship.x, ship.y, 90, 80, 520, 1.0, 3.5, Palette.SHIP, 0, 0);
        burst(ship.x, ship.y, 40, 40, 300, 1.2, 2.5, Color.WHITE, 0, 0);
        addRing(ship.x, ship.y, 220, Palette.SHIP);
        addRing(ship.x, ship.y, 120, Color.WHITE);
        shake = Math.max(shake, 16);
    }

    @Override
    public void onShipRespawned(Ship ship) {
        Sound.get().respawn();
        addRing(ship.x, ship.y, 90, Palette.SHIP);
        burst(ship.x, ship.y, 24, 40, 200, 0.6, 2.5, Palette.SHIP, 0, 0);
    }

    @Override
    public void onTeleport(Ship ship, double fromX, double fromY) {
        Sound.get().teleport();
        // disparition : étincelles qui s'échappent + onde ; arrivée : onde plus grande + flash
        burst(fromX, fromY, 50, 60, 420, 0.7, 3, Palette.SHIP, 0, 0);
        addRing(fromX, fromY, 110, Palette.SHIP);
        burst(ship.x, ship.y, 60, 60, 460, 0.8, 3, Color.WHITE, 0, 0);
        addRing(ship.x, ship.y, 190, Palette.SHIP);
        addRing(ship.x, ship.y, 100, Color.WHITE);
        flash = 0.55;
    }

    // ------------------------------------------------------------------ outils

    private void burst(double x, double y, int count, double minSpeed, double maxSpeed, double life, double size,
                       Color c, double baseVx, double baseVy) {
        for (int i = 0; i < count; i++) {
            double dir = rnd.nextDouble() * Math.PI * 2;
            double sp = minSpeed + rnd.nextDouble() * (maxSpeed - minSpeed);
            particles.emit(x, y, baseVx + Math.cos(dir) * sp, baseVy + Math.sin(dir) * sp,
                    life * (0.5 + rnd.nextDouble() * 0.7), size * (0.5 + rnd.nextDouble()), c);
        }
    }

    private void addRing(double x, double y, double maxRadius, Color c) {
        if (rings >= MAX_RINGS) {
            return;
        }
        ringX[rings] = x;
        ringY[rings] = y;
        ringAge[rings] = 0;
        ringMax[rings] = maxRadius;
        ringColor[rings] = c;
        rings++;
    }
}
