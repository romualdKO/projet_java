package com.esatic.neondrift.client.game;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import javafx.scene.input.KeyCode;

/** Association actions de jeu → touches, modifiable et sauvegardée dans {@code ~/.neondrift/keys.properties}. */
public final class KeyBindings {

    /** Actions configurables. */
    public enum Action {
        THRUST("Propulsion"), LEFT("Rotation gauche"), RIGHT("Rotation droite"), FIRE("Tir"),
        TELEPORT("Téléportation"), CAMERA("Caméra");

        private final String label;

        Action(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private static final Path FILE = Path.of(System.getProperty("user.home"), ".neondrift", "keys.properties");

    private final Map<Action, KeyCode> keys = new EnumMap<>(Action.class);

    public KeyBindings() {
        reset();
    }

    /** Charge les touches sauvegardées (celles par défaut si le fichier manque ou est invalide). */
    public static KeyBindings load() {
        KeyBindings b = new KeyBindings();
        if (Files.isReadable(FILE)) {
            try (InputStream in = Files.newInputStream(FILE)) {
                Properties p = new Properties();
                p.load(in);
                for (Action a : Action.values()) {
                    String v = p.getProperty(a.name());
                    if (v != null) {
                        b.keys.put(a, KeyCode.valueOf(v));
                    }
                }
            } catch (IOException | IllegalArgumentException e) {
                b.reset();
            }
        }
        return b;
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Properties p = new Properties();
            keys.forEach((a, k) -> p.setProperty(a.name(), k.name()));
            try (OutputStream out = Files.newOutputStream(FILE)) {
                p.store(out, "NEON DRIFT - touches");
            }
        } catch (IOException ignored) {
            // la sauvegarde est facultative
        }
    }

    public void reset() {
        keys.put(Action.THRUST, KeyCode.UP);
        keys.put(Action.LEFT, KeyCode.LEFT);
        keys.put(Action.RIGHT, KeyCode.RIGHT);
        keys.put(Action.FIRE, KeyCode.SPACE);
        keys.put(Action.TELEPORT, KeyCode.SHIFT);
        keys.put(Action.CAMERA, KeyCode.C);
    }

    public KeyCode get(Action a) {
        return keys.get(a);
    }

    /** Affecte une touche ; si une autre action l'utilisait, elles échangent leurs touches. */
    public void set(Action a, KeyCode k) {
        KeyCode old = keys.get(a);
        for (Action other : Action.values()) {
            if (other != a && keys.get(other) == k) {
                keys.put(other, old);
            }
        }
        keys.put(a, k);
    }

    /** Touches qui déclenchent l'action : la touche choisie, plus les alternatives AZERTY/QWERTY/flèches. */
    public Set<KeyCode> codes(Action a) {
        Set<KeyCode> s = new LinkedHashSet<>();
        s.add(keys.get(a));
        KeyBindings d = new KeyBindings();
        boolean isDefault = keys.get(a) == d.keys.get(a);
        if (isDefault) { // alternatives tant que l'action n'est pas personnalisée
            switch (a) {
                case THRUST -> s.addAll(Set.of(KeyCode.Z, KeyCode.W));
                case LEFT -> s.addAll(Set.of(KeyCode.Q, KeyCode.A));
                case RIGHT -> s.add(KeyCode.D);
                case TELEPORT -> s.add(KeyCode.E);
                default -> { }
            }
        }
        return s;
    }
}
