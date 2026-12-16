package com.esatic.neondrift.common.model;

/**
 * Entrées d'un joueur pour un tick. C'est la seule chose que le client enverra au serveur.
 *
 * @param thrust   propulsion active
 * @param left     rotation anti-horaire
 * @param right    rotation horaire
 * @param fire     tir (phase 2)
 * @param teleport téléportation (phase 2)
 */
public record InputState(boolean thrust, boolean left, boolean right, boolean fire, boolean teleport) {

    public static final InputState NONE = new InputState(false, false, false, false, false);
}
