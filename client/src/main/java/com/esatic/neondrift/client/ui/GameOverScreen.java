package com.esatic.neondrift.client.ui;

import com.esatic.neondrift.client.render.Palette;
import com.esatic.neondrift.common.protocol.Message.ScoreEntry;
import java.util.List;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

/** Écran de fin de partie : classement final, rejouer ou retour au menu. */
public final class GameOverScreen extends VBox {

    public GameOverScreen(List<ScoreEntry> scores, int myId, String replayText, Runnable onReplay,
                          Runnable onMenu) {
        this(false, scores, myId, replayText, onReplay, onMenu);
    }

    public GameOverScreen(boolean victory, List<ScoreEntry> scores, int myId, String replayText,
                          Runnable onReplay, Runnable onMenu) {
        super(22);
        setAlignment(Pos.CENTER);

        Label title = new Label(victory ? "VICTOIRE" : "GAME OVER");
        title.getStyleClass().add(victory ? "victory-title" : "gameover-title");

        VBox rows = new VBox(8);
        int rank = 1;
        for (ScoreEntry s : scores) {
            rows.getChildren().add(row(rank++, s, s.playerId() == myId));
        }
        Label heading = new Label("CLASSEMENT");
        heading.getStyleClass().add("panel-title");
        VBox panel = new VBox(14, heading, rows);
        panel.getStyleClass().add("panel");
        panel.setMinWidth(420);
        panel.setMaxWidth(460);

        Button replay = MenuScreen.button(replayText, false);
        replay.setOnAction(e -> onReplay.run());
        Button menu = MenuScreen.button("MENU PRINCIPAL", true);
        menu.setOnAction(e -> onMenu.run());
        getChildren().addAll(title, panel, replay, menu);
    }

    private static HBox row(int rank, ScoreEntry s, boolean me) {
        Label r = new Label("#" + rank);
        r.getStyleClass().add("rank");
        Circle dot = new Circle(9, Palette.player(s.color()));
        Label name = new Label(s.name() + (me ? "  (vous)" : ""));
        name.getStyleClass().add("player-name");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label score = new Label(String.format("%06d", s.score()));
        score.getStyleClass().add("score");
        HBox row = new HBox(14, r, dot, name, spacer, score);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("player-row");
        if (rank == 1) {
            row.setStyle("-fx-border-color: #ffe14d; -fx-border-radius: 8; -fx-border-width: 1.5;");
        }
        return row;
    }
}
