package com.esatic.neondrift.client.view;

/** Rocher à dessiner. La forme 3D est dérivée de l'identifiant (graine), donc jamais transmise par le réseau. */
public record AsteroidView(int id, int size, double x, double y, double angle) {
}
