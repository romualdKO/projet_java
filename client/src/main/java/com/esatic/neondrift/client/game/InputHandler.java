package com.esatic.neondrift.client.game;

import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.client.game.KeyBindings.Action;
import java.util.EnumSet;
import java.util.function.Consumer;
import java.util.Set;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;

/**
 * Traduit le clavier en {@link InputState}. Les touches ZQSD (AZERTY), WASD et les flèches
 * sont acceptées tant qu'elles ne sont pas reconfigurées ({@link KeyBindings}) ; une manette est prise en compte.
 */
public class InputHandler {

    private final Set<KeyCode> down = EnumSet.noneOf(KeyCode.class);
    private boolean restartRequested;
    private boolean cameraToggleRequested;
    private boolean escapeRequested;
    private final KeyBindings bindings = KeyBindings.load();
    private final Gamepad gamepad = new Gamepad();
    private Consumer<KeyCode> capture;

    public InputHandler() {
        gamepad.startDetection();
    }

    public KeyBindings bindings() {
        return bindings;
    }

    public Gamepad gamepad() {
        return gamepad;
    }

    /** Le prochain appui de touche est transmis à {@code target} au lieu d'agir sur le jeu (reconfiguration). */
    public void captureNextKey(Consumer<KeyCode> target) {
        capture = target;
    }

    public void attach(Scene scene) {
        scene.setOnKeyPressed(e -> {
            if (capture != null) {
                Consumer<KeyCode> c = capture;
                capture = null;
                if (e.getCode() != KeyCode.ESCAPE) {
                    c.accept(e.getCode());
                } else {
                    c.accept(null);
                }
                e.consume();
                return;
            }
            down.add(e.getCode());
            if (e.getCode() == KeyCode.R) {
                restartRequested = true;
            }
            if (bindings.codes(Action.CAMERA).contains(e.getCode())) {
                cameraToggleRequested = true;
            }
            if (e.getCode() == KeyCode.ESCAPE) {
                escapeRequested = true;
            }
            e.consume(); // empêche la navigation par focus (Espace, flèches)
        });
        scene.setOnKeyReleased(e -> down.remove(e.getCode()));
        scene.windowProperty().addListener((o, a, w) -> {
            if (w != null) {
                w.focusedProperty().addListener((o2, was, focused) -> {
                    if (!focused) {
                        down.clear(); // évite les touches « collées » après perte de focus
                    }
                });
            }
        });
    }

    public InputState current() {
        Gamepad.Reading g = gamepad.read();
        if (g.start()) {
            escapeRequested = true;
        }
        return new InputState(
                held(Action.THRUST) || g.thrust(),
                held(Action.LEFT) || g.left(),
                held(Action.RIGHT) || g.right(),
                held(Action.FIRE) || g.fire(),
                held(Action.TELEPORT) || g.teleport());
    }

    /** Vrai une seule fois par appui sur R. */
    public boolean consumeRestart() {
        boolean r = restartRequested;
        restartRequested = false;
        return r;
    }

    /** Vrai une seule fois par appui sur C (changement de caméra). */
    public boolean consumeCameraToggle() {
        boolean r = cameraToggleRequested;
        cameraToggleRequested = false;
        return r;
    }

    /** Vrai une seule fois par appui sur Échap. */
    public boolean consumeEscape() {
        boolean r = escapeRequested;
        escapeRequested = false;
        return r;
    }

    private boolean held(Action a) {
        for (KeyCode c : bindings.codes(a)) {
            if (down.contains(c)) {
                return true;
            }
        }
        return false;
    }
}
