package com.esatic.neondrift.common.model;

import com.esatic.neondrift.common.GameConstants;

/** Rocher polygonal irrégulier. {@code shape} = multiplicateurs de rayon de chaque sommet. */
public class Asteroid {

    private final int id;
    /** 1 = petit, 2 = moyen, 3 = gros. */
    private final int size;
    private final double[] shape;
    public double x;
    public double y;
    public double vx;
    public double vy;
    public double angle;
    /** Vitesse de rotation propre (rad/s). */
    public double spin;

    public Asteroid(int id, int size, double x, double y, double vx, double vy, double spin, double[] shape) {
        this.id = id;
        this.size = size;
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.spin = spin;
        this.shape = shape;
    }

    public int id() {
        return id;
    }

    public int size() {
        return size;
    }

    public double radius() {
        return GameConstants.ASTEROID_RADII[size - 1];
    }

    public double[] shape() {
        return shape;
    }
}
