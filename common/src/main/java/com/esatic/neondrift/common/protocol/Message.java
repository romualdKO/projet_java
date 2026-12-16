package com.esatic.neondrift.common.protocol;

import com.esatic.neondrift.common.model.InputState;
import java.util.List;

/**
 * Tous les messages échangés entre client et serveur (type somme scellé : le compilateur vérifie
 * que le codec les traite tous). Les noms disent le sens : {@code Hello}, {@code SetReady}, {@code Input},
 * {@code Leave} et {@code Ping} vont du client au serveur, les autres du serveur au client.
 */
public sealed interface Message {

    /** Demande de connexion. {@code token} vide = nouveau joueur ; sinon reprise d'une session après coupure. */
    record Hello(String name, int color, String token) implements Message { }

    /** Réponse à Hello : identifiant du joueur et jeton de reconnexion. */
    record Welcome(int playerId, String token) implements Message { }

    record Reject(String reason) implements Message { }

    record SetReady(boolean ready) implements Message { }

    /** État du lobby ; {@code countdown} &lt; 0 s'il n'y a pas de compte à rebours. */
    record LobbyState(List<PlayerInfo> players, double countdown) implements Message { }

    record GameStart(List<PlayerInfo> players) implements Message { }

    /** Entrées d'un tick ; {@code seq} sert à l'acquittement pour la prédiction côté client. */
    record Input(int seq, InputState input) implements Message { }

    record Snapshot(int tick, List<ShipState> ships, List<AsteroidState> asteroids, List<BulletState> bullets)
            implements Message { }

    /** Événement ponctuel (tir, explosion…) pour déclencher effets et sons. Voir {@link EventKind}. */
    record Event(byte kind, int id, int size, double x, double y, double a, double b) implements Message { }

    record GameOver(List<ScoreEntry> scores) implements Message { }

    record Leave() implements Message { }

    record Ping(long timestamp) implements Message { }

    record Pong(long timestamp) implements Message { }

    // ------------------------------------------------------------------ éléments de snapshot

    record ShipState(int id, double x, double y, double vx, double vy, double angle, int lives, int score,
                     boolean alive, boolean thrusting, double invulnerable, double teleportCooldown, int lastSeq) { }

    record AsteroidState(int id, int size, double x, double y, double angle) { }

    record BulletState(int id, double x, double y, double vx, double vy) { }

    record ScoreEntry(int playerId, String name, int color, int score) { }

    /** Types d'événements. Champs utilisés : voir le serveur ({@code PlayingState}). */
    final class EventKind {
        public static final byte SHOT = 1;
        /** id = vaisseau auteur du tir (-1 si collision), size = taille, x/y = position, a/b = vitesse. */
        public static final byte ASTEROID = 2;
        public static final byte SHIP_DESTROYED = 3;
        public static final byte RESPAWN = 4;
        /** x/y = arrivée, a/b = départ. */
        public static final byte TELEPORT = 5;

        private EventKind() { }
    }
}
