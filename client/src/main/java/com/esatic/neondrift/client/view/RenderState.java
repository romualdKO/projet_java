package com.esatic.neondrift.client.view;

import java.util.List;

/** Instantané complet de ce qu'il faut dessiner à un instant donné. */
public record RenderState(List<ShipView> ships, List<AsteroidView> asteroids, List<BulletView> bullets,
                          int localId) {

    public static final RenderState EMPTY = new RenderState(List.of(), List.of(), List.of(), -1);

    /** Vaisseau du joueur local, ou {@code null}. */
    public ShipView local() {
        for (ShipView s : ships) {
            if (s.id() == localId) {
                return s;
            }
        }
        return null;
    }
}
