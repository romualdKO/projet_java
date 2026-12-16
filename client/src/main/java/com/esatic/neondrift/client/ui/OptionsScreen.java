package com.esatic.neondrift.client.ui;

import com.esatic.neondrift.client.audio.Sound;
import com.esatic.neondrift.client.game.Gamepad;
import com.esatic.neondrift.client.game.KeyBindings;
import com.esatic.neondrift.client.game.KeyBindings.Action;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Options : touches reconfigurables, état de la manette, volumes. */
public final class OptionsScreen extends VBox {

    private final KeyBindings bindings;
    private final Consumer<Consumer<KeyCode>> capture;
    private final VBox rows = new VBox(8);

    public OptionsScreen(KeyBindings bindings, Gamepad gamepad, Consumer<Consumer<KeyCode>> capture,
                         Runnable onBack) {
        super(18);
        this.bindings = bindings;
        this.capture = capture;
        setAlignment(Pos.TOP_CENTER);
        setStyle("-fx-background-color: rgba(2, 4, 14, 0.62);");

        Label title = new Label("OPTIONS");
        title.getStyleClass().add("title-small");

        Label pad = new Label(gamepad.connected()
                ? "Manette détectée : " + gamepad.name()
                : "Aucune manette détectée (branchez-la avant de lancer le jeu)");
        pad.getStyleClass().add("field-label");
        Label padHelp = new Label("Rotation : stick gauche ou croix (toutes manettes). Les autres actions se réassignent :");
        padHelp.getStyleClass().add("field-label");
        padHelp.setWrapText(true);
        VBox padRows = new VBox(6);
        for (Gamepad.Pad p : Gamepad.Pad.values()) {
            Label l = new Label(p.label());
            l.getStyleClass().add("field-label");
            l.setMinWidth(120);
            Button b = new Button(gamepad.mappingOf(p).toUpperCase());
            b.getStyleClass().add("seg");
            b.setFocusTraversable(false);
            b.setMinWidth(110);
            b.setOnAction(e -> {
                b.setText("… bouton …");
                gamepad.learn(p, id -> b.setText(id.toUpperCase()));
            });
            HBox r = new HBox(12, l, b);
            r.setAlignment(Pos.CENTER_LEFT);
            padRows.getChildren().add(r);
        }
        Button padReset = MenuScreen.button("MANETTE PAR DÉFAUT", false);
        padReset.getStyleClass().add("quiet");
        padReset.setOnAction(e -> {
            gamepad.resetMapping();
            padRows.getChildren().forEach(n -> ((Button) ((HBox) n).getChildren().get(1)).setText("AUTO"));
        });

        Label heading = new Label("TOUCHES");
        heading.getStyleClass().add("panel-title");
        Label headingHint = new Label("Cliquez sur une touche, puis appuyez sur la nouvelle (Échap annule).");
        headingHint.getStyleClass().add("field-label");
        refresh();

        Button reset = MenuScreen.button("TOUCHES PAR DÉFAUT", false);
        reset.getStyleClass().add("quiet");
        reset.setOnAction(e -> {
            bindings.reset();
            bindings.save();
            refresh();
        });
        Button back = MenuScreen.button("RETOUR", true);
        back.setOnAction(e -> onBack.run());

        VBox panel = new VBox(12, heading, headingHint, rows, new Region(), volume("MUSIQUE", Sound.get().musicVolume(),
                v -> Sound.get().setMusicVolume(v)), volume("BRUITAGES", Sound.get().sfxVolume(),
                v -> Sound.get().setSfxVolume(v)), pad, padHelp, padRows, padReset);
        panel.getStyleClass().add("panel");
        panel.setMaxWidth(560);
        VBox content = new VBox(16, title, panel, reset, back);
        content.setAlignment(Pos.CENTER);
        content.setStyle("-fx-padding: 24 0 24 0;");
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        scroll.setFocusTraversable(false);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().add(scroll);
    }

    private void refresh() {
        rows.getChildren().clear();
        for (Action a : Action.values()) {
            Label l = new Label(a.label());
            l.getStyleClass().add("player-name");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Button key = new Button(bindings.get(a).getName().toUpperCase());
            key.getStyleClass().add("seg");
            key.setMinWidth(130);
            key.setFocusTraversable(false);
            key.setOnAction(e -> {
                key.setText("… appuyez …");
                capture.accept(code -> {
                    if (code != null) {
                        bindings.set(a, code);
                        bindings.save();
                    }
                    refresh();
                });
            });
            HBox row = new HBox(14, l, spacer, key);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("player-row");
            rows.getChildren().add(row);
        }
    }

    private static HBox volume(String text, double value, java.util.function.DoubleConsumer onChange) {
        Label l = new Label(text);
        l.getStyleClass().add("field-label");
        l.setMinWidth(100);
        Slider s = new Slider(0, 1, value);
        s.setFocusTraversable(false);
        s.valueProperty().addListener((o, a, b) -> onChange.accept(b.doubleValue()));
        HBox.setHgrow(s, Priority.ALWAYS);
        HBox row = new HBox(12, l, s);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }
}
