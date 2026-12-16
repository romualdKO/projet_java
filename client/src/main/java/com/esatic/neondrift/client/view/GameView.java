package com.esatic.neondrift.client.view;

/** Source de ce qu'on affiche : partie solo locale ou état répliqué depuis le serveur. */
public interface GameView {

    RenderState state();

    boolean isGameOver();

    /** Texte d'état affiché discrètement dans le HUD (ex. latence réseau). */
    default String statusLine() {
        return "";
    }

    /** Objectif d'épisode en cours (mode histoire), ou {@code null}. */
    default String objective() {
        return null;
    }

    /** Avancement de l'objectif, de 0 à 1. */
    default double objectiveProgress() {
        return 0;
    }
}
