package com.esatic.neondrift.common;

/**
 * Constantes partagées entre client et serveur. Toutes les distances sont en pixels « monde »,
 * les durées en secondes, les angles en radians (0 = vers la droite, sens horaire à l'écran).
 */
public final class GameConstants {

    private GameConstants() { }

    /** Largeur du monde logique (le client met à l'échelle selon la fenêtre). */
    public static final double WORLD_WIDTH = 1920;
    /** Hauteur du monde logique. */
    public static final double WORLD_HEIGHT = 1080;

    /** Fréquence de simulation fixe. */
    public static final int TICK_RATE = 60;
    /** Pas de temps de simulation. */
    public static final double TICK_DT = 1.0 / TICK_RATE;

    /** Rayon de collision du vaisseau. */
    public static final double SHIP_RADIUS = 24;
    /** Accélération de la propulsion (px/s²). */
    public static final double SHIP_THRUST = 520;
    /** Vitesse de rotation (rad/s). */
    public static final double SHIP_ROTATION_SPEED = 4.2;
    /** Vitesse maximale (px/s). */
    public static final double SHIP_MAX_SPEED = 620;
    /** Amortissement exponentiel léger (1/s) : l'inertie domine mais le vaisseau finit par ralentir. */
    public static final double SHIP_DRAG = 0.35;

    /** Distance du nez du vaisseau à son centre (point d'apparition des balles). */
    public static final double SHIP_NOSE = 46;
    public static final int SHIP_LIVES = 3;
    /** Délai avant réapparition après une destruction. */
    public static final double RESPAWN_DELAY = 2.0;
    /** Durée d'invulnérabilité après réapparition. */
    public static final double INVULNERABLE_TIME = 2.5;

    public static final double BULLET_SPEED = 900;
    public static final double BULLET_LIFE = 1.1;
    public static final double BULLET_RADIUS = 3;
    public static final double FIRE_COOLDOWN = 0.18;

    /** Points gagnés en détruisant un autre vaisseau d'un tir. */
    public static final int PVP_KILL_SCORE = 150;

    public static final double TELEPORT_COOLDOWN = 4.0;
    /** Distance libre minimale (bord à bord) exigée au point d'arrivée d'une téléportation. */
    public static final double TELEPORT_SAFE_DISTANCE = 140;

    /** Rayons des rochers indexés par (taille - 1) : 1 = petit, 2 = moyen, 3 = gros. */
    public static final double[] ASTEROID_RADII = {20, 36, 60};
    /** Points gagnés en détruisant un rocher, indexés par (taille - 1) : les petits rapportent le plus. */
    public static final int[] ASTEROID_SCORE = {100, 50, 20};
    /** Nombre de rochers en dessous duquel le monde en fait apparaître de nouveaux. */
    public static final int ASTEROID_TARGET_COUNT = 8;
    public static final double ASTEROID_SPAWN_INTERVAL = 0.8;
}
