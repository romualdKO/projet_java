package com.esatic.neondrift.common.protocol;

/** Un joueur tel que le voit le lobby. {@code color} = indice dans la palette de 8 couleurs. */
public record PlayerInfo(int id, String name, int color, boolean ready, boolean connected) {
}
