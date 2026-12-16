package com.esatic.neondrift.client.net;

import com.esatic.neondrift.common.protocol.Message;
import com.esatic.neondrift.common.protocol.MessageCodec;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Connexion TCP au serveur. Lecture et écriture dans des threads dédiés : le thread JavaFX n'est jamais bloqué,
 * il dépose ses messages dans une file et récupère les messages reçus avec {@link #poll()}.
 */
public final class NetworkClient implements AutoCloseable {

    private final Socket socket;
    private final BlockingQueue<byte[]> outbox = new LinkedBlockingQueue<>();
    private final ConcurrentLinkedQueue<Message> inbox = new ConcurrentLinkedQueue<>();
    private volatile boolean connected = true;

    private NetworkClient(Socket socket) {
        this.socket = socket;
    }

    /** Se connecte (bloquant jusqu'au délai donné) : à appeler hors du thread JavaFX. */
    public static NetworkClient connect(String host, int port, int timeoutMs) throws IOException {
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, port), timeoutMs);
        s.setTcpNoDelay(true);
        NetworkClient c = new NetworkClient(s);
        c.startThreads();
        return c;
    }

    private void startThreads() {
        Thread reader = new Thread(() -> {
            try (DataInputStream in = new DataInputStream(socket.getInputStream())) {
                while (connected) {
                    inbox.add(MessageCodec.read(in));
                }
            } catch (IOException e) {
                // connexion perdue ou fermée
            } finally {
                connected = false;
            }
        }, "client-read");
        Thread writer = new Thread(() -> {
            try (DataOutputStream out = new DataOutputStream(socket.getOutputStream())) {
                while (connected) {
                    byte[] frame = outbox.take();
                    out.write(frame);
                    if (outbox.isEmpty()) {
                        out.flush();
                    }
                }
            } catch (IOException | InterruptedException e) {
                // fin
            } finally {
                connected = false;
            }
        }, "client-write");
        reader.setDaemon(true);
        writer.setDaemon(true);
        reader.start();
        writer.start();
    }

    /** Met le message en file d'envoi (ne bloque jamais). */
    public void send(Message m) {
        if (connected) {
            outbox.add(MessageCodec.encode(m));
        }
    }

    /** Prochain message reçu, ou {@code null} s'il n'y en a pas. */
    public Message poll() {
        return inbox.poll();
    }

    public boolean isConnected() {
        return connected;
    }

    @Override
    public void close() {
        if (connected) {
            send(new Message.Leave());
        }
        // laisse une courte chance au Leave de partir avant de fermer
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(150);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            connected = false;
            try {
                socket.close();
            } catch (IOException ignored) {
                // déjà fermé
            }
        }, "client-close");
        t.setDaemon(true);
        t.start();
    }
}
