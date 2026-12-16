package com.esatic.neondrift.client.render;

import javafx.scene.paint.Color;

/** Couleurs néon partagées par le rendu et les effets. */
public final class Palette {

    public static final Color SHIP = Color.web("#00f0ff");
    public static final Color BULLET = Color.web("#fff6c8");
    /** Indexé par (taille - 1) : petit = jaune, moyen = magenta, gros = orange. */
    private static final Color[] ASTEROIDS = {Color.web("#ffd23f"), Color.web("#ff4fd8"), Color.web("#ff7a3d")};
    private static final Color[] PLAYERS = {
        Color.web("#00f0ff"), Color.web("#ff3df2"), Color.web("#9dff3d"), Color.web("#ff9d2f"),
        Color.web("#9a6bff"), Color.web("#ff4d6d"), Color.web("#ffe14d"), Color.web("#8ec5ff")};

    private Palette() { }

    public static Color asteroid(int size) {
        return ASTEROIDS[size - 1];
    }

    /** Couleur d'un joueur (8 couleurs distinctes). */
    public static Color player(int index) {
        return PLAYERS[Math.floorMod(index, PLAYERS.length)];
    }

    public static int playerCount() {
        return PLAYERS.length;
    }
}
