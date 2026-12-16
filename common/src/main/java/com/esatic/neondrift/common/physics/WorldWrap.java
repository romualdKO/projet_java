package com.esatic.neondrift.common.physics;

/** Monde torique : ce qui sort d'un bord réapparaît du côté opposé. */
public final class WorldWrap {

    private WorldWrap() { }

    /** Ramène {@code v} dans l'intervalle [0, size[. */
    public static double wrap(double v, double size) {
        double r = v % size;
        return r < 0 ? r + size : r;
    }

    /** Interpolation linéaire sur un axe torique : passe par le chemin le plus court à travers le bord. */
    public static double lerp(double a, double b, double t, double size) {
        return wrap(a + shortestDelta(a, b, size) * t, size);
    }

    /** Plus court déplacement signé de {@code from} vers {@code to} sur un axe torique. */
    public static double shortestDelta(double from, double to, double size) {
        double d = wrap(to - from, size);
        return d > size / 2 ? d - size : d;
    }
}
