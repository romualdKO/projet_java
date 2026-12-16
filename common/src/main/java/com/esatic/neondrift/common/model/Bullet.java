package com.esatic.neondrift.common.model;

/** Projectile tiré par un vaisseau. */
public class Bullet {

    private final int id;
    private final int ownerId;
    public double x;
    public double y;
    public double vx;
    public double vy;
    /** Durée de vie restante. */
    public double life;

    public Bullet(int id, int ownerId, double x, double y, double vx, double vy, double life) {
        this.id = id;
        this.ownerId = ownerId;
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.life = life;
    }

    public int id() {
        return id;
    }

    public int ownerId() {
        return ownerId;
    }
}
