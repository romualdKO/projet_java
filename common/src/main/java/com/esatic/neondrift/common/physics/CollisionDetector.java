package com.esatic.neondrift.common.physics;

import com.esatic.neondrift.common.GameConstants;

/** Détection de collisions cercle/cercle sur un monde torique. */
public final class CollisionDetector {

    private CollisionDetector() { }

    /** Distance entre deux points en tenant compte du wrap-around. */
    public static double torusDistance(double ax, double ay, double bx, double by) {
        double dx = WorldWrap.shortestDelta(ax, bx, GameConstants.WORLD_WIDTH);
        double dy = WorldWrap.shortestDelta(ay, by, GameConstants.WORLD_HEIGHT);
        return Math.hypot(dx, dy);
    }

    public static boolean circlesOverlap(double ax, double ay, double ar, double bx, double by, double br) {
        double dx = WorldWrap.shortestDelta(ax, bx, GameConstants.WORLD_WIDTH);
        double dy = WorldWrap.shortestDelta(ay, by, GameConstants.WORLD_HEIGHT);
        double r = ar + br;
        return dx * dx + dy * dy <= r * r;
    }
}
