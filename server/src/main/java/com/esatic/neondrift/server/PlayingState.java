package com.esatic.neondrift.server;

import com.esatic.neondrift.common.ai.BotController;
import com.esatic.neondrift.common.model.Asteroid;
import com.esatic.neondrift.common.model.Bullet;
import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.model.Ship;
import com.esatic.neondrift.common.protocol.Message;
import com.esatic.neondrift.common.protocol.Message.AsteroidState;
import com.esatic.neondrift.common.protocol.Message.BulletState;
import com.esatic.neondrift.common.protocol.Message.EventKind;
import com.esatic.neondrift.common.protocol.Message.ScoreEntry;
import com.esatic.neondrift.common.protocol.Message.ShipState;
import com.esatic.neondrift.common.protocol.MessageCodec;
import com.esatic.neondrift.common.protocol.PlayerInfo;
import com.esatic.neondrift.common.sim.GameListener;
import com.esatic.neondrift.common.sim.World;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Partie en cours : le serveur est la seule autorité. Il simule le {@link World} à 60 Hz avec les dernières
 * entrées reçues de chaque joueur (et celles des pilotes automatiques), diffuse un snapshot à 30 Hz et relaie
 * les événements (tirs, explosions…).
 */
final class PlayingState implements ServerState {

    /** Les identifiants à partir de cette valeur désignent des pilotes automatiques. */
    static final int BOT_ID_BASE = 1000;

    private static final Logger LOG = LoggerFactory.getLogger(PlayingState.class);
    private static final String[] BOT_NAMES = {"ALPHA", "BRAVO", "CHARLIE", "DELTA", "ECHO", "FOXTROT"};
    private static final int INITIAL_ASTEROIDS = 8;
    private static final int SNAPSHOT_EVERY_N_TICKS = 2; // 60 Hz / 2 = 30 Hz
    /** Un joueur déconnecté plus longtemps que cela est éliminé. */
    private static final double RECONNECT_GRACE_SECONDS = 30;

    private record Bot(PlayerInfo info, BotController controller) { }

    private final GameServer server;
    private final World world = new World(System.nanoTime());
    private final Map<Integer, InputState> inputs = new HashMap<>();
    private final List<Bot> bots = new ArrayList<>();
    private int tick;

    PlayingState(GameServer server) {
        this.server = server;
        Set<Integer> usedColors = new HashSet<>();
        for (PlayerSlot p : server.players()) {
            world.addShip(p.id());
            usedColors.add(p.color());
        }
        int color = 0;
        for (int i = 0; i < server.botCount(); i++) {
            while (usedColors.contains(color % 8) && usedColors.size() < 8) {
                color++;
            }
            int id = BOT_ID_BASE + i;
            PlayerInfo info = new PlayerInfo(id, BOT_NAMES[i % BOT_NAMES.length] + " (IA)", color % 8, true, true);
            usedColors.add(color % 8);
            bots.add(new Bot(info, new BotController(server.botDifficulty(), System.nanoTime() + i)));
            world.addShip(id);
        }
        world.spawnInitialAsteroids(INITIAL_ASTEROIDS);
        world.addListener(new EventForwarder());
    }

    @Override
    public void onEnter() {
        LOG.info("partie lancée avec {} joueur(s) et {} pilote(s) automatique(s)", server.players().size(),
                bots.size());
        server.broadcast(new Message.GameStart(allInfos()));
    }

    private List<PlayerInfo> allInfos() {
        List<PlayerInfo> all = new ArrayList<>(server.playerInfos());
        bots.forEach(b -> all.add(b.info()));
        return all;
    }

    @Override
    public void onTick(double dt) {
        inputs.clear();
        for (PlayerSlot p : server.players()) {
            inputs.put(p.id(), p.connected() ? p.lastInput() : InputState.NONE);
            if (!p.connected() && p.secondsDisconnected() > RECONNECT_GRACE_SECONDS) {
                world.eliminate(p.id());
            }
        }
        for (Bot b : bots) {
            Ship s = world.ship(b.info().id());
            inputs.put(s.id(), b.controller().decide(world, s, dt));
        }
        world.step(inputs, dt);
        tick++;
        if (tick % SNAPSHOT_EVERY_N_TICKS == 0) {
            server.broadcastFrame(MessageCodec.encode(buildSnapshot()), true);
        }
        if (isOver()) {
            finish();
        }
    }

    /** Fin de partie : plus aucun humain en vie, ou tous les pilotes automatiques éliminés (s'il y en a). */
    private boolean isOver() {
        boolean humanAlive = world.ships().stream()
                .anyMatch(s -> s.id() < BOT_ID_BASE && !s.isEliminated());
        boolean botAlive = world.ships().stream()
                .anyMatch(s -> s.id() >= BOT_ID_BASE && !s.isEliminated());
        return !humanAlive || (!bots.isEmpty() && !botAlive);
    }

    @Override
    public void onMessage(PlayerSlot player, Message message) {
        if (message instanceof Message.Input in) {
            player.setInput(in.seq(), in.input());
        }
    }

    @Override
    public void onJoin(PlayerSlot player) {
        // jamais appelé : acceptsNewPlayers() est faux
    }

    @Override
    public void onReconnect(PlayerSlot player) {
        LOG.info("{} est revenu dans la partie", player.name());
        player.send(new Message.GameStart(allInfos()));
    }

    @Override
    public void onDisconnect(PlayerSlot player) {
        LOG.info("{} s'est déconnecté, {} s pour revenir", player.name(), (int) RECONNECT_GRACE_SECONDS);
    }

    @Override
    public boolean acceptsNewPlayers() {
        return false;
    }

    private void finish() {
        Map<Integer, PlayerInfo> byId = new HashMap<>();
        allInfos().forEach(i -> byId.put(i.id(), i));
        List<ScoreEntry> scores = new ArrayList<>();
        for (Ship s : world.ships()) {
            PlayerInfo i = byId.get(s.id());
            if (i != null) {
                scores.add(new ScoreEntry(i.id(), i.name(), i.color(), s.score));
            }
        }
        scores.sort(Comparator.comparingInt(ScoreEntry::score).reversed());
        LOG.info("partie terminée : {}", scores);
        server.broadcast(new Message.GameOver(scores));
        server.players().removeIf(p -> !p.connected());
        server.setState(new LobbyState(server));
    }

    private Message.Snapshot buildSnapshot() {
        List<ShipState> ships = new ArrayList<>();
        for (Ship s : world.ships()) {
            PlayerSlot p = server.player(s.id());
            ships.add(new ShipState(s.id(), s.x, s.y, s.vx, s.vy, s.angle, s.lives, s.score, s.alive, s.thrusting,
                    s.invulnerable, s.teleportCooldown, p == null ? 0 : p.lastSeq()));
        }
        List<AsteroidState> rocks = new ArrayList<>(world.asteroids().size());
        for (Asteroid a : world.asteroids()) {
            rocks.add(new AsteroidState(a.id(), a.size(), a.x, a.y, a.angle));
        }
        List<BulletState> bullets = new ArrayList<>(world.bullets().size());
        for (Bullet b : world.bullets()) {
            bullets.add(new BulletState(b.id(), b.x, b.y, b.vx, b.vy));
        }
        return new Message.Snapshot(tick, ships, rocks, bullets);
    }

    /** Observateur du monde : traduit les événements de jeu en messages fiables pour tous les clients. */
    private final class EventForwarder implements GameListener {

        @Override
        public void onShot(Ship s) {
            server.broadcast(new Message.Event(EventKind.SHOT, s.id(), 0, s.x, s.y, s.angle, 0));
        }

        @Override
        public void onAsteroidExploded(Asteroid a, Ship by) {
            server.broadcast(new Message.Event(EventKind.ASTEROID, by == null ? -1 : by.id(), a.size(),
                    a.x, a.y, a.vx, a.vy));
        }

        @Override
        public void onShipDestroyed(Ship s) {
            server.broadcast(new Message.Event(EventKind.SHIP_DESTROYED, s.id(), 0, s.x, s.y, 0, 0));
        }

        @Override
        public void onShipRespawned(Ship s) {
            server.broadcast(new Message.Event(EventKind.RESPAWN, s.id(), 0, s.x, s.y, 0, 0));
        }

        @Override
        public void onTeleport(Ship s, double fromX, double fromY) {
            server.broadcast(new Message.Event(EventKind.TELEPORT, s.id(), 0, s.x, s.y, fromX, fromY));
        }
    }
}
