package com.esatic.neondrift.client.ui;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/** Calque d'interface posé sur le jeu : affiche un écran à la fois avec une transition douce. */
public final class ScreenHost extends StackPane {

    private Node current;

    public ScreenHost() {
        setPickOnBounds(false); // les zones vides ne captent pas la souris
    }

    public Node current() {
        return current;
    }

    public void show(Node screen) {
        getChildren().setAll(screen);
        current = screen;
        screen.setOpacity(0);
        screen.setTranslateY(18);
        FadeTransition fade = new FadeTransition(Duration.millis(320), screen);
        fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Duration.millis(320), screen);
        slide.setToY(0);
        slide.setInterpolator(Interpolator.EASE_OUT);
        new ParallelTransition(fade, slide).play();
    }

    public void clear() {
        getChildren().clear();
        current = null;
    }
}
