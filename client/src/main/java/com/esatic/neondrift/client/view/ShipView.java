package com.esatic.neondrift.client.view;

/** Vue « en lecture seule » d'un vaisseau pour le rendu (indépendante de la source : solo ou réseau). */
public record ShipView(int id, String name, int color, double x, double y, double angle, double vx, double vy,
                       boolean alive, boolean thrusting, double invulnerable, int lives, int score,
                       double teleportCooldown) {

    public double speed() {
        return Math.hypot(vx, vy);
    }
}
