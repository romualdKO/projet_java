package com.esatic.neondrift.client.ui;

import com.esatic.neondrift.client.render.Palette;
import com.esatic.neondrift.common.protocol.PlayerInfo;
import java.util.List;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

/** Salle d'attente : liste des joueurs avec leur état « prêt », bouton prêt, compte à rebours. */
public final class LobbyScreen extends HBox {

    private final VBox rows = new VBox(8);
    private final Label countdownLabel = new Label();
    private final Label hint = new Label();
    private final Button readyButton = MenuScreen.button("JE SUIS PRÊT", false);
    private final Label address = new Label();
    private List<PlayerInfo> shown = List.of();
    private double shownCountdown = -2;
    private int shownMyId = -1;
    private boolean myReady;

    public LobbyScreen(String serverText, Consumer<Boolean> onReady, Runnable onLeave) {
        setMaxWidth(Double.MAX_VALUE);
        setMaxHeight(Double.MAX_VALUE);

        Label title = new Label("SALLE D'ATTENTE");
        title.getStyleClass().add("panel-title");
        address.setText("Serveur : " + serverText);
        address.getStyleClass().add("field-label");
        hint.getStyleClass().add("field-label");
        hint.setWrapText(true);
        countdownLabel.getStyleClass().add("countdown");

        VBox panel = new VBox(14, title, address, rows, hint);
        panel.getStyleClass().add("panel");
        panel.setMaxWidth(460);
        panel.setMinWidth(420);

        readyButton.setOnAction(e -> onReady.accept(!myReady));
        Button leave = MenuScreen.button("QUITTER", true);
        leave.setOnAction(e -> onLeave.run());

        readyButton.setMaxWidth(Double.MAX_VALUE);
        leave.setMaxWidth(Double.MAX_VALUE);
        VBox column = new VBox(18, panel, countdownLabel, readyButton, leave);
        column.getStyleClass().add("menu-column");
        column.setAlignment(Pos.CENTER_LEFT);
        column.setPrefWidth(600);
        column.setMinWidth(520);
        column.setMaxWidth(640);
        Region right = new Region();
        right.setMouseTransparent(true);
        HBox.setHgrow(right, Priority.ALWAYS);
        getChildren().addAll(column, right);
    }

    /** Met à jour l'affichage ; ne reconstruit les lignes que si le contenu a changé. */
    public void update(List<PlayerInfo> players, int myId, double countdown) {
        if (!players.equals(shown) || myId != shownMyId) {
            shown = players;
            shownMyId = myId;
            rows.getChildren().clear();
            myReady = false;
            for (PlayerInfo p : players) {
                rows.getChildren().add(row(p, p.id() == myId));
                if (p.id() == myId) {
                    myReady = p.ready();
                }
            }
            long ready = players.stream().filter(PlayerInfo::ready).count();
            hint.setText(players.size() + " joueur(s) · " + ready + " prêt(s) — la partie démarre quand tout le monde est prêt");
            readyButton.setText(myReady ? "ANNULER" : "JE SUIS PRÊT");
            readyButton.getStyleClass().remove("ready");
            if (myReady) {
                readyButton.getStyleClass().add("ready");
            }
        }
        if (countdown != shownCountdown) {
            shownCountdown = countdown;
            countdownLabel.setText(countdown < 0 ? "" : String.valueOf((int) Math.ceil(countdown)));
        }
    }

    private static HBox row(PlayerInfo p, boolean me) {
        Circle dot = new Circle(9, Palette.player(p.color()));
        Label name = new Label(p.name() + (me ? "  (vous)" : ""));
        name.getStyleClass().add("player-name");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label state = new Label(!p.connected() ? "DÉCONNECTÉ" : p.ready() ? "PRÊT" : "EN ATTENTE");
        state.getStyleClass().add("player-state");
        state.setStyle("-fx-text-fill: " + (!p.connected() ? "#ff6b86" : p.ready() ? "#7dff6a" : "#ffd27f") + ";");
        HBox row = new HBox(14, dot, name, spacer, state);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("player-row");
        return row;
    }
}
