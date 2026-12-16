package com.esatic.neondrift.server;

import com.esatic.neondrift.common.protocol.Message;

/**
 * État du serveur (pattern State) : le comportement face aux messages, aux ticks et aux connexions
 * dépend de la phase (lobby ou partie en cours).
 */
interface ServerState {

    /** Appelé une fois, lors de l'entrée dans cet état. */
    void onEnter();

    /** Un tick de 1/60 s. */
    void onTick(double dt);

    void onMessage(PlayerSlot player, Message message);

    void onJoin(PlayerSlot player);

    void onReconnect(PlayerSlot player);

    void onDisconnect(PlayerSlot player);

    /** Faux : les nouveaux joueurs sont refusés (partie en cours). */
    boolean acceptsNewPlayers();
}
