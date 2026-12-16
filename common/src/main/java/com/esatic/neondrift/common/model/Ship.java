package com.esatic.neondrift.common.model;

import com.esatic.neondrift.common.GameConstants;

/** État d'un vaisseau. Modèle volontairement simple : la logique vit dans {@code PhysicsEngine} et {@code World}. */
public class Ship {

    private final int id;
    public double x;
    public double y;
    public double vx;
    public double vy;
    /** Orientation en radians (0 = droite). */
    public double angle;

    public int lives = GameConstants.SHIP_LIVES;
    public int score;
    /** Vrai tant que le vaisseau vole ; faux pendant l'attente de réapparition ou une fois éliminé. */
    public boolean alive = true;
    /** Propulsion active ce tick (sert au rendu : flamme, particules). */
    public boolean thrusting;
    public double fireCooldown;
    public double teleportCooldown;
    /** Temps d'invulnérabilité restant. */
    public double invulnerable;
    /** Temps restant avant réapparition (si mort avec des vies restantes). */
    public double respawnTimer;

    public Ship(int id, double x, double y, double angle) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.angle = angle;
    }

    /** Vaisseau placé au centre du monde, pointant vers le haut. */
    public static Ship atCenter(int id) {
        return new Ship(id, GameConstants.WORLD_WIDTH / 2, GameConstants.WORLD_HEIGHT / 2, -Math.PI / 2);
    }

    public int id() {
        return id;
    }

    public double speed() {
        return Math.hypot(vx, vy);
    }

    /** Éliminé = plus de vies et plus en vol : ne reviendra pas. */
    public boolean isEliminated() {
        return !alive && lives <= 0;
    }
}
