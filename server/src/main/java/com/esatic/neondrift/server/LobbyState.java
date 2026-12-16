package com.esatic.neondrift.server;

import com.esatic.neondrift.common.protocol.Message;

/** Salle d'attente : les joueurs se déclarent prêts ; quand tous le sont, un compte à rebours lance la partie. */
final class LobbyState implements ServerState {

    private final GameServer server;
    private double countdown = -1;
    private int lastBroadcastSecond = -1;

    LobbyState(GameServer server) {
        this.server = server;
    }

    @Override
    public void onEnter() {
        server.players().forEach(p -> p.setReady(false));
        broadcastLobby();
    }

    @Override
    public void onTick(double dt) {
        if (countdown < 0) {
            return;
        }
        countdown -= dt;
        int sec = (int) Math.ceil(countdown);
        if (sec != lastBroadcastSecond) {
            lastBroadcastSecond = sec;
            broadcastLobby();
        }
        if (countdown <= 0) {
            server.setState(new PlayingState(server));
        }
    }

    @Override
    public void onMessage(PlayerSlot player, Message message) {
        if (message instanceof Message.SetReady r) {
            player.setReady(r.ready());
            evaluate();
            broadcastLobby();
        }
    }

    @Override
    public void onJoin(PlayerSlot player) {
        evaluate();
        broadcastLobby();
    }

    @Override
    public void onReconnect(PlayerSlot player) {
        broadcastLobby();
    }

    @Override
    public void onDisconnect(PlayerSlot player) {
        server.removePlayer(player);
        evaluate();
        broadcastLobby();
    }

    @Override
    public boolean acceptsNewPlayers() {
        return true;
    }

    /** Lance ou annule le compte à rebours selon que tout le monde est prêt. */
    private void evaluate() {
        var players = server.players();
        boolean allReady = players.size() >= server.minPlayers()
                && players.stream().allMatch(p -> p.connected() && p.ready());
        if (allReady && countdown < 0) {
            countdown = server.countdownSeconds();
            lastBroadcastSecond = -1;
        } else if (!allReady) {
            countdown = -1;
        }
    }

    private void broadcastLobby() {
        server.broadcast(new Message.LobbyState(server.playerInfos(), countdown < 0 ? -1 : Math.max(0, countdown)));
    }
}
