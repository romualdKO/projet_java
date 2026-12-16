package com.esatic.neondrift.server;

import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.protocol.Message;
import com.esatic.neondrift.common.protocol.PlayerInfo;

/** Un joueur côté serveur. Survit à une coupure réseau (identifié par son jeton) le temps d'une reconnexion. */
final class PlayerSlot {

    private final int id;
    private final String token;
    private String name;
    private int color;
    private boolean ready;
    private ClientConnection connection;
    private InputState lastInput = InputState.NONE;
    private int lastSeq;
    private long disconnectedAtNanos;

    PlayerSlot(int id, String token, String name, int color) {
        this.id = id;
        this.token = token;
        this.name = name;
        this.color = color;
    }

    int id() {
        return id;
    }

    String token() {
        return token;
    }

    String name() {
        return name;
    }

    int color() {
        return color;
    }

    boolean ready() {
        return ready;
    }

    void setReady(boolean ready) {
        this.ready = ready;
    }

    InputState lastInput() {
        return lastInput;
    }

    int lastSeq() {
        return lastSeq;
    }

    void setInput(int seq, InputState input) {
        this.lastSeq = seq;
        this.lastInput = input;
    }

    boolean connected() {
        return connection != null && !connection.isClosed();
    }

    ClientConnection connection() {
        return connection;
    }

    void attach(ClientConnection c) {
        connection = c;
        c.setSlot(this);
        lastInput = InputState.NONE;
    }

    void detach() {
        connection = null;
        lastInput = InputState.NONE;
        disconnectedAtNanos = System.nanoTime();
    }

    /** Secondes écoulées depuis la déconnexion. */
    double secondsDisconnected() {
        return connected() ? 0 : (System.nanoTime() - disconnectedAtNanos) / 1e9;
    }

    PlayerInfo info() {
        return new PlayerInfo(id, name, color, ready, connected());
    }

    void send(Message m) {
        if (connection != null) {
            connection.send(m);
        }
    }
}
