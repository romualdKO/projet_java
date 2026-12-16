package com.esatic.neondrift.client.net;

import com.esatic.neondrift.client.view.AsteroidView;
import com.esatic.neondrift.client.view.BulletView;
import com.esatic.neondrift.client.view.GameView;
import com.esatic.neondrift.client.view.RenderState;
import com.esatic.neondrift.client.view.ShipView;
import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.model.Asteroid;
import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.model.Ship;
import com.esatic.neondrift.common.physics.CollisionDetector;
import com.esatic.neondrift.common.physics.PhysicsEngine;
import com.esatic.neondrift.common.physics.WorldWrap;
import com.esatic.neondrift.common.protocol.Message;
import com.esatic.neondrift.common.protocol.Message.AsteroidState;
import com.esatic.neondrift.common.protocol.Message.BulletState;
import com.esatic.neondrift.common.protocol.Message.EventKind;
import com.esatic.neondrift.common.protocol.Message.ScoreEntry;
import com.esatic.neondrift.common.protocol.Message.ShipState;
import com.esatic.neondrift.common.protocol.PlayerInfo;
import com.esatic.neondrift.common.sim.GameListener;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * État de jeu répliqué depuis le serveur, côté client. Trois techniques masquent la latence :
 * <ul>
 *   <li><b>prédiction</b> : le vaisseau local est simulé immédiatement avec la même physique que le serveur ;</li>
 *   <li><b>réconciliation</b> : à chaque snapshot, on repart de l'état serveur et on rejoue les entrées pas
 *       encore acquittées (champ {@code lastSeq}) ;</li>
 *   <li><b>interpolation</b> : tout le reste est affiché ~100 ms dans le passé, entre deux snapshots connus.</li>
 * </ul>
 * Tous les accès se font depuis le thread JavaFX, sauf {@link #connect()} et la reconnexion (threads dédiés).
 */
public final class NetGame implements GameView {

    /** Phase de la session côté client. */
    public enum Phase { CONNECTING, LOBBY, PLAYING, GAME_OVER, RECONNECTING, FAILED }

    /** Retard d'affichage des entités distantes, en ticks serveur (6 ticks = 100 ms). */
    static final double INTERP_DELAY_TICKS = 6;
    private static final int MAX_SNAPSHOTS = 40;
    private static final int MAX_PENDING_INPUTS = 180;
    private static final double SNAP_DISTANCE = 120;
    private static final long PING_EVERY_NANOS = 2_000_000_000L;

    private record TimedSnapshot(long arrivalNanos, Message.Snapshot snap) { }

    private record PendingEvent(long arrivalNanos, Message.Event event) { }

    private record PendingInput(int seq, InputState input) { }

    private final String host;
    private final int port;
    private final String name;
    private final int color;
    private final GameListener listener;

    private volatile NetworkClient net;
    private volatile Phase phase = Phase.CONNECTING;
    private volatile String error = "";
    private String token = "";
    private int myId = -1;

    private List<PlayerInfo> lobby = List.of();
    private double countdown = -1;
    private List<ScoreEntry> scores = List.of();
    private final Map<Integer, PlayerInfo> infos = new HashMap<>();

    private final Deque<TimedSnapshot> snapshots = new ArrayDeque<>();
    private final Deque<PendingEvent> events = new ArrayDeque<>();
    private final Deque<PendingInput> pending = new ArrayDeque<>();
    private Ship predicted;
    private int nextSeq;
    private double tickOffset;
    private boolean tickOffsetInit;
    private long lastPing;
    private volatile double rttMillis;
    private volatile boolean reconnecting;

    public NetGame(String host, int port, String name, int color, GameListener listener) {
        this.host = host;
        this.port = port;
        this.name = name;
        this.color = color;
        this.listener = listener;
    }

    // ------------------------------------------------------------------ accès pour l'interface

    public Phase phase() {
        return phase;
    }

    public String error() {
        return error;
    }

    public int myId() {
        return myId;
    }

    public List<PlayerInfo> lobby() {
        return lobby;
    }

    public double countdown() {
        return countdown;
    }

    public List<ScoreEntry> scores() {
        return scores;
    }

    public double rttMillis() {
        return rttMillis;
    }

    public String serverText() {
        return host + ":" + port;
    }

    // ------------------------------------------------------------------ connexion

    /** Connexion initiale (bloquant : à appeler dans un thread dédié). */
    public void connect() throws IOException {
        net = NetworkClient.connect(host, port, 4000);
        net.send(new Message.Hello(name, color, token));
    }

    /** Quitte proprement la partie. */
    public void leave() {
        NetworkClient n = net;
        if (n != null) {
            n.close();
        }
        reconnecting = false;
    }

    private void startReconnect() {
        if (reconnecting) {
            return;
        }
        reconnecting = true;
        phase = Phase.RECONNECTING;
        Thread t = new Thread(() -> {
            for (int attempt = 1; attempt <= 20 && reconnecting; attempt++) {
                try {
                    NetworkClient n = NetworkClient.connect(host, port, 2000);
                    n.send(new Message.Hello(name, color, token));
                    net = n;
                    reconnecting = false;
                    return;
                } catch (IOException e) {
                    sleep(1500);
                }
            }
            if (reconnecting) {
                reconnecting = false;
                error = "Connexion perdue avec le serveur";
                phase = Phase.FAILED;
            }
        }, "client-reconnect");
        t.setDaemon(true);
        t.start();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------ boucle (thread JavaFX)

    /** Traite les messages reçus et déclenche les événements dont l'heure est venue. À appeler à chaque image. */
    public void pump() {
        NetworkClient n = net;
        if (n == null) {
            return;
        }
        long now = System.nanoTime();
        Message m;
        while ((m = n.poll()) != null) {
            handle(m, now);
        }
        if (!n.isConnected() && !reconnecting && (phase == Phase.LOBBY || phase == Phase.PLAYING
                || phase == Phase.CONNECTING && !token.isEmpty())) {
            startReconnect();
        } else if (!n.isConnected() && phase == Phase.CONNECTING && token.isEmpty() && !reconnecting) {
            error = error.isEmpty() ? "Connexion fermée par le serveur" : error;
            phase = Phase.FAILED;
        }
        if (n.isConnected() && now - lastPing > PING_EVERY_NANOS) {
            lastPing = now;
            n.send(new Message.Ping(now));
        }
        fireDueEvents(now);
    }

    /** À appeler à chaque tick fixe (60 Hz) pendant la partie : envoie les entrées et prédit le vaisseau local. */
    public void tick(InputState input) {
        if (phase != Phase.PLAYING || net == null) {
            return;
        }
        int seq = ++nextSeq;
        net.send(new Message.Input(seq, input));
        pending.addLast(new PendingInput(seq, input));
        while (pending.size() > MAX_PENDING_INPUTS) {
            pending.removeFirst();
        }
        if (predicted != null && predicted.alive) {
            PhysicsEngine.stepShip(predicted, input, GameConstants.TICK_DT);
            predicted.thrusting = input.thrust();
        }
    }

    /** Déclare / retire l'état « prêt » dans le lobby. */
    public void setReady(boolean ready) {
        if (net != null) {
            net.send(new Message.SetReady(ready));
        }
    }

    /** Retourne au lobby après l'écran de fin (le serveur y est déjà). */
    public void backToLobby() {
        phase = Phase.LOBBY;
    }

    private void handle(Message m, long now) {
        switch (m) {
            case Message.Welcome w -> {
                myId = w.playerId();
                token = w.token();
                if (phase == Phase.CONNECTING || phase == Phase.RECONNECTING) {
                    phase = Phase.LOBBY;
                }
            }
            case Message.Reject r -> {
                error = r.reason();
                phase = Phase.FAILED;
                reconnecting = false;
            }
            case Message.LobbyState l -> {
                lobby = l.players();
                countdown = l.countdown();
                if (phase == Phase.RECONNECTING || phase == Phase.CONNECTING) {
                    phase = Phase.LOBBY;
                }
            }
            case Message.GameStart s -> {
                infos.clear();
                s.players().forEach(p -> infos.put(p.id(), p));
                if (phase != Phase.PLAYING) {
                    resetGameBuffers();
                }
                phase = Phase.PLAYING;
            }
            case Message.Snapshot s -> onSnapshot(s, now);
            case Message.Event e -> events.addLast(new PendingEvent(now, e));
            case Message.GameOver g -> {
                scores = g.scores();
                phase = Phase.GAME_OVER;
            }
            case Message.Pong p -> rttMillis = (now - p.timestamp()) / 1e6;
            default -> { }
        }
    }

    private void resetGameBuffers() {
        snapshots.clear();
        events.clear();
        pending.clear();
        predicted = null;
        tickOffsetInit = false;
    }

    // ------------------------------------------------------------------ snapshots, prédiction, réconciliation

    private void onSnapshot(Message.Snapshot s, long now) {
        snapshots.addLast(new TimedSnapshot(now, s));
        while (snapshots.size() > MAX_SNAPSHOTS) {
            snapshots.removeFirst();
        }
        double sample = s.tick() - now / 1e9 * GameConstants.TICK_RATE;
        if (!tickOffsetInit) {
            tickOffset = sample;
            tickOffsetInit = true;
        } else {
            tickOffset += (sample - tickOffset) * 0.1; // lissage de la gigue d'arrivée
        }
        for (ShipState st : s.ships()) {
            if (st.id() == myId) {
                reconcile(st);
                break;
            }
        }
    }

    private void reconcile(ShipState server) {
        Ship ref = toShip(server);
        pending.removeIf(p -> p.seq() <= server.lastSeq());
        if (server.alive()) {
            for (PendingInput p : pending) {
                PhysicsEngine.stepShip(ref, p.input(), GameConstants.TICK_DT);
            }
        }
        if (predicted == null || !server.alive() || !predicted.alive
                || CollisionDetector.torusDistance(predicted.x, predicted.y, ref.x, ref.y) > SNAP_DISTANCE) {
            predicted = ref; // téléportation, mort, réapparition ou grosse divergence : on recale net
        } else {
            predicted.x = WorldWrap.lerp(predicted.x, ref.x, 0.3, GameConstants.WORLD_WIDTH);
            predicted.y = WorldWrap.lerp(predicted.y, ref.y, 0.3, GameConstants.WORLD_HEIGHT);
            predicted.vx = ref.vx;
            predicted.vy = ref.vy;
            predicted.angle = ref.angle;
        }
        predicted.alive = server.alive();
        predicted.invulnerable = server.invulnerable();
        predicted.teleportCooldown = server.teleportCooldown();
        predicted.lives = server.lives();
        predicted.score = server.score();
    }

    private static Ship toShip(ShipState s) {
        Ship ship = new Ship(s.id(), s.x(), s.y(), s.angle());
        ship.vx = s.vx();
        ship.vy = s.vy();
        ship.alive = s.alive();
        ship.thrusting = s.thrusting();
        ship.lives = s.lives();
        ship.score = s.score();
        ship.invulnerable = s.invulnerable();
        ship.teleportCooldown = s.teleportCooldown();
        return ship;
    }

    // ------------------------------------------------------------------ événements

    private void fireDueEvents(long now) {
        long delay = (long) (INTERP_DELAY_TICKS / GameConstants.TICK_RATE * 1e9);
        while (!events.isEmpty()) {
            PendingEvent pe = events.peekFirst();
            boolean mine = pe.event().id() == myId && pe.event().kind() != EventKind.ASTEROID;
            if (!mine && now - pe.arrivalNanos() < delay) {
                break; // les événements des autres attendent que le rendu interpolé les rattrape
            }
            events.removeFirst();
            dispatch(pe.event());
        }
    }

    private void dispatch(Message.Event e) {
        switch (e.kind()) {
            case EventKind.SHOT -> listener.onShot(new Ship(e.id(), e.x(), e.y(), e.a()));
            case EventKind.ASTEROID -> listener.onAsteroidExploded(
                    new Asteroid(0, e.size(), e.x(), e.y(), e.a(), e.b(), 0, new double[0]), null);
            case EventKind.SHIP_DESTROYED -> listener.onShipDestroyed(new Ship(e.id(), e.x(), e.y(), 0));
            case EventKind.RESPAWN -> listener.onShipRespawned(new Ship(e.id(), e.x(), e.y(), 0));
            case EventKind.TELEPORT -> listener.onTeleport(new Ship(e.id(), e.x(), e.y(), 0), e.a(), e.b());
            default -> { }
        }
    }

    // ------------------------------------------------------------------ GameView : interpolation

    @Override
    public boolean isGameOver() {
        return phase == Phase.GAME_OVER;
    }

    @Override
    public String statusLine() {
        return String.format("Ping %.0f ms · %s", rttMillis, serverText());
    }

    @Override
    public RenderState state() {
        if (snapshots.isEmpty()) {
            return RenderState.EMPTY;
        }
        double nowTicks = System.nanoTime() / 1e9 * GameConstants.TICK_RATE + tickOffset;
        double renderTick = nowTicks - INTERP_DELAY_TICKS;

        TimedSnapshot older = null;
        TimedSnapshot newer = snapshots.peekLast();
        for (TimedSnapshot t : snapshots) {
            if (t.snap().tick() <= renderTick) {
                older = t;
            } else {
                newer = t;
                break;
            }
        }
        double alpha = 1;
        if (older == null) {
            older = snapshots.peekFirst();
            alpha = 1;
            newer = older;
        } else if (older != newer) {
            double span = newer.snap().tick() - older.snap().tick();
            alpha = span <= 0 ? 1 : Math.max(0, Math.min(1, (renderTick - older.snap().tick()) / span));
        }
        Message.Snapshot a = older.snap();
        Message.Snapshot b = newer.snap();

        Map<Integer, ShipState> aShips = new HashMap<>();
        a.ships().forEach(s -> aShips.put(s.id(), s));
        List<ShipView> ships = new ArrayList<>(b.ships().size());
        for (ShipState sb : b.ships()) {
            ShipState sa = aShips.getOrDefault(sb.id(), sb);
            ships.add(shipView(sa, sb, alpha));
        }

        Map<Integer, AsteroidState> aRocks = new HashMap<>();
        a.asteroids().forEach(r -> aRocks.put(r.id(), r));
        List<AsteroidView> rocks = new ArrayList<>(b.asteroids().size());
        for (AsteroidState rb : b.asteroids()) {
            AsteroidState ra = aRocks.getOrDefault(rb.id(), rb);
            rocks.add(new AsteroidView(rb.id(), rb.size(),
                    WorldWrap.lerp(ra.x(), rb.x(), alpha, GameConstants.WORLD_WIDTH),
                    WorldWrap.lerp(ra.y(), rb.y(), alpha, GameConstants.WORLD_HEIGHT),
                    WorldWrap.lerp(ra.angle(), rb.angle(), alpha, 2 * Math.PI)));
        }

        Map<Integer, BulletState> aBullets = new HashMap<>();
        a.bullets().forEach(x -> aBullets.put(x.id(), x));
        List<BulletView> bullets = new ArrayList<>(b.bullets().size());
        for (BulletState bb : b.bullets()) {
            BulletState ba = aBullets.getOrDefault(bb.id(), bb);
            bullets.add(new BulletView(bb.id(),
                    WorldWrap.lerp(ba.x(), bb.x(), alpha, GameConstants.WORLD_WIDTH),
                    WorldWrap.lerp(ba.y(), bb.y(), alpha, GameConstants.WORLD_HEIGHT), bb.vx(), bb.vy()));
        }
        return new RenderState(ships, rocks, bullets, myId);
    }

    private ShipView shipView(ShipState sa, ShipState sb, double alpha) {
        PlayerInfo info = infos.get(sb.id());
        String pname = info == null ? "?" : info.name();
        int pcolor = info == null ? 0 : info.color();
        if (sb.id() == myId && predicted != null && predicted.alive && sb.alive()) {
            // vaisseau local : état prédit (aucun retard), le reste vient du dernier snapshot
            return new ShipView(sb.id(), pname, pcolor, predicted.x, predicted.y, predicted.angle,
                    predicted.vx, predicted.vy, true, predicted.thrusting, sb.invulnerable(), sb.lives(),
                    sb.score(), sb.teleportCooldown());
        }
        return new ShipView(sb.id(), pname, pcolor,
                WorldWrap.lerp(sa.x(), sb.x(), alpha, GameConstants.WORLD_WIDTH),
                WorldWrap.lerp(sa.y(), sb.y(), alpha, GameConstants.WORLD_HEIGHT),
                WorldWrap.lerp(sa.angle(), sb.angle(), alpha, 2 * Math.PI),
                sb.vx(), sb.vy(), sb.alive(), sb.thrusting(), sb.invulnerable(), sb.lives(), sb.score(),
                sb.teleportCooldown());
    }
}
