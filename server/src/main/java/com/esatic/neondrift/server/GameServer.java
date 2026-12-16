package com.esatic.neondrift.server;

import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.ai.Difficulty;
import com.esatic.neondrift.common.protocol.Message;
import com.esatic.neondrift.common.protocol.MessageCodec;
import com.esatic.neondrift.common.protocol.PlayerInfo;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.LockSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Serveur de jeu. Modèle de threads : les threads réseau ne touchent jamais à l'état du jeu ; ils déposent
 * leurs messages dans une file ({@link #post}) que la boucle de jeu (unique thread) vide à chaque tick.
 * Aucun verrou n'est donc nécessaire sur l'état.
 */
public final class GameServer implements AutoCloseable {

    public static final int DEFAULT_PORT = 5555;
    private static final int MAX_PLAYERS = 8;
    private static final int MAX_NAME = 16;
    private static final Logger LOG = LoggerFactory.getLogger(GameServer.class);

    private final int requestedPort;
    private final int minPlayers;
    private final double countdownSeconds;
    private final ConcurrentLinkedQueue<Runnable> inbox = new ConcurrentLinkedQueue<>();
    private final Map<Integer, PlayerSlot> players = new LinkedHashMap<>();
    private ServerState state;
    private int nextPlayerId = 1;
    private volatile boolean running;
    private ServerSocket serverSocket;

    private final int botCount;
    private final Difficulty botDifficulty;

    public GameServer(int port, int minPlayers, double countdownSeconds) {
        this(port, minPlayers, countdownSeconds, 0, Difficulty.NORMAL);
    }

    /**
     * @param botCount      nombre de pilotes automatiques ajoutés à chaque partie (0 à 6)
     * @param botDifficulty niveau de ces pilotes
     */
    public GameServer(int port, int minPlayers, double countdownSeconds, int botCount, Difficulty botDifficulty) {
        this.requestedPort = port;
        this.minPlayers = minPlayers;
        this.countdownSeconds = countdownSeconds;
        this.botCount = Math.max(0, Math.min(6, botCount));
        this.botDifficulty = botDifficulty;
    }

    // ------------------------------------------------------------------ cycle de vie

    public void start() throws IOException {
        serverSocket = new ServerSocket();
        serverSocket.setReuseAddress(true);
        serverSocket.bind(new InetSocketAddress(requestedPort));
        running = true;
        state = new LobbyState(this);
        state.onEnter();
        Thread accept = new Thread(this::acceptLoop, "accept");
        accept.setDaemon(true);
        accept.start();
        Thread loop = new Thread(this::gameLoop, "game-loop");
        loop.setDaemon(true);
        loop.start();
        LOG.info("serveur NEON DRIFT en écoute sur le port {} (joueurs minimum : {})", port(), minPlayers);
        for (String ip : localAddresses()) {
            LOG.info("les joueurs du réseau peuvent se connecter à : {}:{}", ip, port());
        }
    }

    /** Port réellement utilisé (utile quand on demande le port 0). */
    public int port() {
        return serverSocket.getLocalPort();
    }

    @Override
    public void close() {
        running = false;
        try {
            serverSocket.close();
        } catch (IOException ignored) {
            // déjà fermé
        }
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket s = serverSocket.accept();
                new ClientConnection(s, this).start();
            } catch (IOException e) {
                if (running) {
                    LOG.warn("accept : {}", e.toString());
                }
            }
        }
    }

    /** Boucle à pas fixe 60 Hz avec accumulateur (rattrape les retards sans dériver). */
    private void gameLoop() {
        final long step = (long) (1e9 / GameConstants.TICK_RATE);
        long last = System.nanoTime();
        long acc = 0;
        while (running) {
            long now = System.nanoTime();
            acc += Math.min(now - last, 250_000_000L);
            last = now;
            Runnable r;
            while ((r = inbox.poll()) != null) {
                try {
                    r.run();
                } catch (RuntimeException e) {
                    LOG.error("erreur de traitement d'un message", e);
                }
            }
            while (acc >= step) {
                try {
                    state.onTick(GameConstants.TICK_DT);
                } catch (RuntimeException e) {
                    LOG.error("erreur de simulation", e);
                }
                acc -= step;
            }
            LockSupport.parkNanos(1_000_000);
        }
    }

    // ------------------------------------------------------------------ entrées réseau (autres threads)

    void post(Runnable r) {
        inbox.add(r);
    }

    void onMessage(ClientConnection c, Message m) {
        post(() -> route(c, m));
    }

    void onClosed(ClientConnection c) {
        post(() -> {
            PlayerSlot p = c.slot();
            if (p != null && p.connection() == c) {
                p.detach();
                state.onDisconnect(p);
            }
        });
    }

    // ------------------------------------------------------------------ traitement (thread de jeu)

    private void route(ClientConnection c, Message m) {
        if (m instanceof Message.Hello h) {
            handleHello(c, h);
            return;
        }
        PlayerSlot p = c.slot();
        if (p == null || p.connection() != c) {
            return; // message avant Hello : ignoré
        }
        switch (m) {
            case Message.Ping ping -> c.send(new Message.Pong(ping.timestamp()));
            case Message.Leave leave -> c.close();
            default -> state.onMessage(p, m);
        }
    }

    private void handleHello(ClientConnection c, Message.Hello h) {
        if (c.slot() != null) {
            return;
        }
        PlayerSlot known = h.token().isEmpty() ? null : byToken(h.token());
        if (known != null) {
            if (known.connected()) {
                c.send(new Message.Reject("Session déjà connectée"));
                return;
            }
            known.attach(c);
            c.send(new Message.Welcome(known.id(), known.token()));
            LOG.info("reconnexion de {} (id {})", known.name(), known.id());
            state.onReconnect(known);
            return;
        }
        if (!state.acceptsNewPlayers()) {
            c.send(new Message.Reject("Partie en cours, réessayez plus tard"));
            return;
        }
        if (players.size() >= MAX_PLAYERS) {
            c.send(new Message.Reject("Serveur plein"));
            return;
        }
        PlayerSlot p = new PlayerSlot(nextPlayerId++, UUID.randomUUID().toString(), uniqueName(h.name()),
                freeColor(h.color()));
        players.put(p.id(), p);
        p.attach(c);
        c.send(new Message.Welcome(p.id(), p.token()));
        LOG.info("{} a rejoint (id {})", p.name(), p.id());
        state.onJoin(p);
    }

    private String uniqueName(String requested) {
        String base = requested == null ? "" : requested.strip();
        if (base.isEmpty()) {
            base = "Pilote";
        }
        if (base.length() > MAX_NAME) {
            base = base.substring(0, MAX_NAME);
        }
        String name = base;
        for (int n = 2; names().contains(name); n++) {
            name = base + " " + n;
        }
        return name;
    }

    private List<String> names() {
        return players.values().stream().map(PlayerSlot::name).toList();
    }

    /** Couleur demandée si libre, sinon la première libre. */
    private int freeColor(int wanted) {
        for (int i = 0; i < MAX_PLAYERS; i++) {
            int c = (wanted + i + MAX_PLAYERS) % MAX_PLAYERS;
            if (players.values().stream().noneMatch(p -> p.color() == c)) {
                return c;
            }
        }
        return 0;
    }

    private PlayerSlot byToken(String token) {
        for (PlayerSlot p : players.values()) {
            if (p.token().equals(token)) {
                return p;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ services pour les états

    Collection<PlayerSlot> players() {
        return players.values();
    }

    PlayerSlot player(int id) {
        return players.get(id);
    }

    void removePlayer(PlayerSlot p) {
        players.remove(p.id());
    }

    int minPlayers() {
        return minPlayers;
    }

    int botCount() {
        return botCount;
    }

    Difficulty botDifficulty() {
        return botDifficulty;
    }

    double countdownSeconds() {
        return countdownSeconds;
    }

    List<PlayerInfo> playerInfos() {
        List<PlayerInfo> list = new ArrayList<>();
        players.values().forEach(p -> list.add(p.info()));
        return list;
    }

    void setState(ServerState next) {
        state = next;
        next.onEnter();
    }

    void broadcast(Message m) {
        broadcastFrame(MessageCodec.encode(m), false);
    }

    void broadcastFrame(byte[] frame, boolean droppable) {
        for (PlayerSlot p : players.values()) {
            if (p.connection() != null) {
                p.connection().send(frame, droppable);
            }
        }
    }

    // ------------------------------------------------------------------ point d'entrée

    public static void main(String[] args) throws IOException, InterruptedException {
        int port = DEFAULT_PORT;
        int min = 1;
        int bots = 0;
        Difficulty difficulty = Difficulty.NORMAL;
        for (String a : args) {
            if (a.startsWith("--port=")) {
                port = Integer.parseInt(a.substring(7));
            } else if (a.startsWith("--min-players=")) {
                min = Integer.parseInt(a.substring(14));
            } else if (a.startsWith("--bots=")) {
                bots = Integer.parseInt(a.substring(7));
            } else if (a.startsWith("--difficulty=")) {
                difficulty = Difficulty.parse(a.substring(13));
            } else if (a.matches("\\d+")) {
                port = Integer.parseInt(a);
            }
        }
        GameServer server = new GameServer(port, min, 3.0, bots, difficulty);
        server.start();
        Thread.currentThread().join(); // le serveur tourne jusqu'à Ctrl+C
    }

    /** Adresses IPv4 de cette machine (à communiquer aux autres joueurs). */
    private static java.util.List<String> localAddresses() {
        java.util.List<String> out = new java.util.ArrayList<>();
        try {
            for (var ni : java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())) {
                if (ni.isUp() && !ni.isLoopback() && !ni.isVirtual()) {
                    for (var a : java.util.Collections.list(ni.getInetAddresses())) {
                        if (a instanceof java.net.Inet4Address) {
                            out.add(a.getHostAddress());
                        }
                    }
                }
            }
        } catch (java.net.SocketException ignored) {
            // pas d'interface exploitable : on n'affiche rien
        }
        return out;
    }
}
