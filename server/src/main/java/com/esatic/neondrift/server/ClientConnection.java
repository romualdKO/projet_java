package com.esatic.neondrift.server;

import com.esatic.neondrift.common.protocol.Message;
import com.esatic.neondrift.common.protocol.MessageCodec;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Une connexion TCP cliente : un thread lit les messages entrants, un autre écrit les trames sortantes
 * depuis une file. La boucle de jeu n'écrit donc jamais directement sur le réseau (elle ne peut pas être bloquée
 * par un client lent).
 */
final class ClientConnection {

    private static final Logger LOG = LoggerFactory.getLogger(ClientConnection.class);
    /** Au-delà, les snapshots (remplaçables) sont abandonnés pour ce client lent. */
    private static final int DROP_SNAPSHOTS_ABOVE = 90;
    private static final int MAX_QUEUE = 600;
    private static final int READ_TIMEOUT_MS = 10_000;

    private final Socket socket;
    private final GameServer server;
    private final BlockingQueue<byte[]> outbox = new LinkedBlockingQueue<>(MAX_QUEUE);
    private volatile boolean closed;
    private PlayerSlot slot;

    ClientConnection(Socket socket, GameServer server) throws IOException {
        this.socket = socket;
        this.server = server;
        socket.setTcpNoDelay(true); // pas de regroupement de paquets : on privilégie la latence
        socket.setSoTimeout(READ_TIMEOUT_MS);
    }

    void start() {
        Thread reader = new Thread(this::readLoop, "net-read-" + socket.getRemoteSocketAddress());
        Thread writer = new Thread(this::writeLoop, "net-write-" + socket.getRemoteSocketAddress());
        reader.setDaemon(true);
        writer.setDaemon(true);
        reader.start();
        writer.start();
    }

    PlayerSlot slot() {
        return slot;
    }

    void setSlot(PlayerSlot slot) {
        this.slot = slot;
    }

    boolean isClosed() {
        return closed;
    }

    void send(Message m) {
        send(MessageCodec.encode(m), false);
    }

    /** @param droppable vrai pour un état remplaçable (snapshot) qu'on peut sauter si le client est en retard */
    void send(byte[] frame, boolean droppable) {
        if (closed) {
            return;
        }
        if (droppable && outbox.size() > DROP_SNAPSHOTS_ABOVE) {
            return;
        }
        if (!outbox.offer(frame)) {
            LOG.warn("file de sortie pleine, déconnexion de {}", socket.getRemoteSocketAddress());
            close();
        }
    }

    private void readLoop() {
        try (DataInputStream in = new DataInputStream(socket.getInputStream())) {
            while (!closed) {
                server.onMessage(this, MessageCodec.read(in));
            }
        } catch (IOException e) {
            if (!closed) {
                LOG.info("connexion fermée ({}): {}", socket.getRemoteSocketAddress(), e.toString());
            }
        } finally {
            close();
        }
    }

    private void writeLoop() {
        try (DataOutputStream out = new DataOutputStream(socket.getOutputStream())) {
            while (!closed) {
                byte[] frame = outbox.take();
                out.write(frame);
                if (outbox.isEmpty()) {
                    out.flush();
                }
            }
        } catch (IOException | InterruptedException e) {
            // fermeture normale ou client parti
        } finally {
            close();
        }
    }

    void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            socket.close();
        } catch (IOException ignored) {
            // rien à faire
        }
        server.onClosed(this);
    }
}
