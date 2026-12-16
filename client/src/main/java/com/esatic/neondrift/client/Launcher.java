package com.esatic.neondrift.client;

/** Lanceur non-JavaFX : nécessaire pour démarrer depuis un jar « fat » sans module-path. */
public final class Launcher {

    private Launcher() { }

    public static void main(String[] args) {
        App.main(args);
    }
}
