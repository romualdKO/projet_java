package com.esatic.neondrift.common.sim;

import com.esatic.neondrift.common.model.Asteroid;
import com.esatic.neondrift.common.model.Ship;

/**
 * Observateur des événements de jeu (pattern Observer). Le client s'en sert pour les effets
 * (particules, sons) ; le serveur s'en servira pour diffuser les événements fiables.
 */
public interface GameListener {

    default void onShot(Ship ship) { }

    /** @param destroyedBy vaisseau auteur du tir, ou {@code null} (collision avec un vaisseau). */
    default void onAsteroidExploded(Asteroid asteroid, Ship destroyedBy) { }

    default void onShipDestroyed(Ship ship) { }

    default void onShipRespawned(Ship ship) { }

    /** Appelé après le déplacement : {@code ship.x/y} = arrivée, {@code fromX/fromY} = départ. */
    default void onTeleport(Ship ship, double fromX, double fromY) { }
}
