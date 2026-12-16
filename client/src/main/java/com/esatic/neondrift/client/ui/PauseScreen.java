package com.esatic.neondrift.client.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import com.esatic.neondrift.client.audio.Sound;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Écran de pause : reprendre, changer de caméra, revenir au menu principal. */
public final class PauseScreen extends VBox {

    public PauseScreen(boolean freezes, Runnable onResume, Runnable onCamera, Runnable onOptions,
                       Runnable onMenu) {
        super(16);
        setAlignment(Pos.CENTER);
        setStyle("-fx-background-color: rgba(2, 4, 14, 0.55);");

        Label title = new Label("PAUSE");
        title.getStyleClass().add("title-small");
        Label note = new Label(freezes ? "La partie est suspendue" : "En ligne : la partie continue pendant la pause");
        note.getStyleClass().add("subtitle");

        Button resume = MenuScreen.button("REPRENDRE", false);
        resume.setOnAction(e -> onResume.run());
        Button camera = MenuScreen.button("CHANGER DE CAMÉRA", false);
        camera.setOnAction(e -> onCamera.run());
        Button options = MenuScreen.button("OPTIONS · TOUCHES", false);
        options.setOnAction(e -> onOptions.run());
        Button menu = MenuScreen.button("MENU PRINCIPAL", true);
        menu.setOnAction(e -> onMenu.run());
        Slider music = slider(Sound.get().musicVolume(), v -> Sound.get().setMusicVolume(v));
        Slider sfx = slider(Sound.get().sfxVolume(), v -> Sound.get().setSfxVolume(v));
        VBox volumes = new VBox(8, volumeRow("MUSIQUE", music), volumeRow("BRUITAGES", sfx));
        volumes.setMaxWidth(340);
        getChildren().addAll(title, note, resume, camera, options, volumes, menu);
    }

    private static HBox volumeRow(String text, Slider s) {
        Label l = new Label(text);
        l.getStyleClass().add("field-label");
        l.setMinWidth(100);
        HBox row = new HBox(12, l, s);
        row.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(s, javafx.scene.layout.Priority.ALWAYS);
        return row;
    }

    private static Slider slider(double value, java.util.function.DoubleConsumer onChange) {
        Slider s = new Slider(0, 1, value);
        s.valueProperty().addListener((o, a, b) -> onChange.accept(b.doubleValue()));
        s.setFocusTraversable(false);
        return s;
    }
}
