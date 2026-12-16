package com.esatic.neondrift.client.ui;

import javafx.animation.Timeline;
import javafx.animation.KeyFrame;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** Écran de récit : briefing d'épisode, fin d'épisode, échec ou épilogue. Le texte s'écrit lettre par lettre. */
public final class StoryScreen extends HBox {

    public StoryScreen(String kicker, String title, String body, String objective, String mainText,
                       Runnable onMain, String secondText, Runnable onSecond) {
        setMaxWidth(Double.MAX_VALUE);
        setMaxHeight(Double.MAX_VALUE);

        Label k = new Label(kicker);
        k.getStyleClass().add("subtitle");
        Label t = new Label(title);
        t.getStyleClass().add("title-small");
        t.setWrapText(true);
        Label text = new Label("");
        text.getStyleClass().add("story-text");
        text.setWrapText(true);
        text.setMaxWidth(520);

        VBox column = new VBox(16, k, t, text);
        column.getStyleClass().add("menu-column");
        column.setAlignment(Pos.CENTER_LEFT);
        column.setPrefWidth(640);
        column.setMaxWidth(680);
        if (objective != null) {
            Label o = new Label("OBJECTIF : " + objective);
            o.getStyleClass().add("objective");
            column.getChildren().add(o);
        }
        Button main = MenuScreen.button(mainText, false);
        main.setMaxWidth(Double.MAX_VALUE);
        main.setOnAction(e -> onMain.run());
        column.getChildren().add(main);
        if (secondText != null) {
            Button second = MenuScreen.button(secondText, true);
            second.getStyleClass().add("quiet");
            second.setMaxWidth(Double.MAX_VALUE);
            second.setOnAction(e -> onSecond.run());
            column.getChildren().add(second);
        }

        Region right = new Region();
        right.setMouseTransparent(true);
        HBox.setHgrow(right, Priority.ALWAYS);
        getChildren().addAll(column, right);

        // machine à écrire ; un clic sur le texte l'affiche en entier
        int[] n = {0};
        Timeline tl = new Timeline(new KeyFrame(Duration.millis(22), e -> {
            n[0] = Math.min(body.length(), n[0] + 1);
            text.setText(body.substring(0, n[0]));
        }));
        tl.setCycleCount(body.length());
        tl.play();
        text.setOnMouseClicked(e -> {
            tl.stop();
            text.setText(body);
        });
    }
}
