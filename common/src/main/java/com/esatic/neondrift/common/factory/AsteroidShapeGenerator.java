package com.esatic.neondrift.common.factory;

import java.util.Random;

/** Génère des contours de rochers irréguliers : chaque sommet a un rayon aléatoire entre 0,70 et 1,12. */
public final class AsteroidShapeGenerator {

    public static final double MIN_FACTOR = 0.70;
    public static final double MAX_FACTOR = 1.12;

    private AsteroidShapeGenerator() { }

    /** Nombre de sommets selon la taille (les gros rochers sont plus détaillés). */
    public static int vertexCount(int size) {
        return 7 + size * 2; // 9, 11, 13
    }

    public static double[] generate(Random rnd, int size) {
        double[] shape = new double[vertexCount(size)];
        for (int i = 0; i < shape.length; i++) {
            shape[i] = MIN_FACTOR + rnd.nextDouble() * (MAX_FACTOR - MIN_FACTOR);
        }
        return shape;
    }
}
