package com.esatic.neondrift.client.ui;

import com.esatic.neondrift.client.render.Palette;
import com.esatic.neondrift.common.ai.Difficulty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * Menu principal : colonne à gauche (titre, jouer en solo contre l'ordinateur, multijoueur, quitter), le
 * vaisseau en vitrine 3D occupant la droite de l'écran.
 */
public final class MenuScreen extends HBox {

    /** Actions déclenchées par le menu. */
    public interface Actions {
        void solo(String name, int color, int bots, Difficulty difficulty);

        void connect(String name, String host, int port, int color);

        void story(String name, int color);

        void options();

        void quit();
    }

    private final VBox column = new VBox(18);
    private final VBox mainPanel = new VBox(14);
    private final VBox soloPanel = new VBox(14);
    private final VBox onlinePanel = new VBox(12);
    private final Label status = new Label();
    private final Button connectButton = button("SE CONNECTER", true);
    private final TextField name = field("Pilote", "Pseudo");
    private final Circle[] swatches = new Circle[Palette.playerCount()];
    private final ToggleGroup botGroup = new ToggleGroup();
    private final ToggleGroup diffGroup = new ToggleGroup();
    private final Node profileBox;
    private int selectedColor;

    public MenuScreen(Actions actions, String initialName) {
        name.setText(initialName);
        profileBox = profile();
        setMaxWidth(Double.MAX_VALUE);
        setMaxHeight(Double.MAX_VALUE);

        Label title = new Label("NEON DRIFT");
        title.getStyleClass().add("title");
        Label subtitle = new Label("COMBAT SPATIAL · SOLO & RÉSEAU");
        subtitle.getStyleClass().add("subtitle");

        buildMain(actions);
        buildSolo(actions);
        buildOnline(actions);
        show(mainPanel);

        Label version = new Label("Projet Master 1 · Java 21 · JavaFX 3D");
        version.getStyleClass().add("footer");
        Region grow = new Region();
        VBox.setVgrow(grow, Priority.ALWAYS);

        column.getStyleClass().add("menu-column");
        column.setAlignment(Pos.CENTER_LEFT);
        column.setPrefWidth(600);
        column.setMinWidth(520);
        column.setMaxWidth(640);
        column.getChildren().addAll(grow, title, subtitle, mainPanel, soloPanel, onlinePanel,
                spacer(), version);
        Region right = new Region();
        right.setMouseTransparent(true);
        HBox.setHgrow(right, Priority.ALWAYS);
        getChildren().addAll(column, right);
    }

    private static Region spacer() {
        Region r = new Region();
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    private void show(VBox panel) {
        for (VBox p : new VBox[] {mainPanel, soloPanel, onlinePanel}) {
            p.setVisible(p == panel);
            p.setManaged(p == panel);
        }
        // le profil (pseudo + couleur) est partagé : un seul jeu de champs, déplacé dans le panneau affiché
        soloPanel.getChildren().remove(profileBox);
        onlinePanel.getChildren().remove(profileBox);
        if (panel == soloPanel || panel == onlinePanel) {
            panel.getChildren().add(1, profileBox);
        }
        setStatus("", false);
        setBusy(false);
    }

    private void buildMain(Actions actions) {
        Button solo = button("JOUER EN SOLO", false);
        Button online = button("MULTIJOUEUR EN RÉSEAU", true);
        Button options = button("OPTIONS  ·  TOUCHES & MANETTE", false);
        options.getStyleClass().add("quiet");
        options.setOnAction(e -> actions.options());
        Button quit = button("QUITTER", false);
        quit.getStyleClass().add("quiet");
        solo.setOnAction(e -> show(soloPanel));
        online.setOnAction(e -> show(onlinePanel));
        quit.setOnAction(e -> actions.quit());
        mainPanel.setPadding(new Insets(26, 0, 0, 0));
        mainPanel.getChildren().addAll(solo, online, options, quit);
    }

    private void buildSolo(Actions actions) {
        Label heading = new Label("SOLO");
        heading.getStyleClass().add("panel-title");

        HBox bots = new HBox(8);
        for (int n = 0; n <= 4; n++) {
            ToggleButton b = new ToggleButton(n == 0 ? "Aucun" : String.valueOf(n));
            b.getStyleClass().add("seg");
            b.setToggleGroup(botGroup);
            b.setUserData(n);
            b.setFocusTraversable(false);
            b.setSelected(n == 2);
            bots.getChildren().add(b);
        }
        keepOneSelected(botGroup);

        HBox diffs = new HBox(8);
        for (Difficulty d : Difficulty.values()) {
            ToggleButton b = new ToggleButton(d.label());
            b.getStyleClass().add("seg");
            b.setToggleGroup(diffGroup);
            b.setUserData(d);
            b.setFocusTraversable(false);
            b.setSelected(d == Difficulty.NORMAL);
            diffs.getChildren().add(b);
        }
        keepOneSelected(diffGroup);

        Button story = button("MODE HISTOIRE  ·  5 ÉPISODES", false);
        story.setOnAction(e -> actions.story(pseudo(), selectedColor));
        Button play = button("PARTIE LIBRE", true);
        play.getStyleClass().add("quiet");
        play.setOnAction(e -> actions.solo(pseudo(), selectedColor,
                0, Difficulty.NORMAL));
        Button back = button("RETOUR", false);
        back.getStyleClass().add("quiet");
        back.setOnAction(e -> show(mainPanel));

        soloPanel.getStyleClass().add("panel");
        soloPanel.setMaxWidth(470);
        soloPanel.getChildren().addAll(heading, story, play, back);
        fullWidth(story, play, back);
    }

    private void buildOnline(Actions actions) {
        Label heading = new Label("MULTIJOUEUR");
        heading.getStyleClass().add("panel-title");

        TextField host = field("localhost", "Adresse IP du serveur");
        TextField port = field("5555", "Port");
        port.setMaxWidth(110);

        status.getStyleClass().add("status");
        status.setWrapText(true);
        status.setMaxWidth(400);

        connectButton.setOnAction(e -> {
            int p;
            try {
                p = Integer.parseInt(port.getText().strip());
                if (p < 1 || p > 65535) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException ex) {
                setStatus("Port invalide (1 à 65535)", true);
                return;
            }
            if (host.getText().isBlank()) {
                setStatus("Indiquez l'adresse du serveur", true);
                return;
            }
            setBusy(true);
            setStatus("Connexion en cours…", false);
            actions.connect(pseudo(), host.getText().strip(), p, selectedColor);
        });
        Button back = button("RETOUR", false);
        back.getStyleClass().add("quiet");
        back.setOnAction(e -> show(mainPanel));

        HBox hostRow = new HBox(10, labeled("Serveur", host), labeled("Port", port));
        onlinePanel.getStyleClass().add("panel");
        onlinePanel.setMaxWidth(470);
        onlinePanel.getChildren().addAll(heading, hostRow, status, connectButton, back);
        fullWidth(connectButton, back);
    }

    /** Profil commun au solo et au réseau : pseudo + couleur du vaisseau (un seul jeu de champs, déplacé). */
    private Node profile() {
        HBox colors = new HBox(10);
        colors.setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < swatches.length; i++) {
            Circle c = new Circle(13, Palette.player(i));
            c.setStrokeWidth(3);
            c.setStyle("-fx-cursor: hand;");
            final int idx = i;
            c.setOnMouseClicked(e -> selectColor(idx));
            swatches[i] = c;
            colors.getChildren().add(c);
        }
        selectColor(selectedColor);
        return new VBox(12, labeled("Pseudo", name), labeled("Couleur du vaisseau", colors));
    }

    private String pseudo() {
        String n = name.getText().strip();
        return n.isEmpty() ? "Pilote" : n;
    }

    private static void keepOneSelected(ToggleGroup g) {
        g.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null && old != null) {
                old.setSelected(true);
            }
        });
    }

    private static void fullWidth(Button... buttons) {
        for (Button b : buttons) {
            b.setMaxWidth(Double.MAX_VALUE);
        }
    }

    /** Affiche le panneau multijoueur avec un message (retour d'une connexion échouée, par exemple). */
    public void showOnlineWith(String message) {
        show(onlinePanel);
        setStatus(message, true);
    }

    public void setStatus(String text, boolean error) {
        status.setText(text);
        status.getStyleClass().remove("error");
        if (error) {
            status.getStyleClass().add("error");
        }
    }

    public void setBusy(boolean busy) {
        connectButton.setDisable(busy);
    }

    private void selectColor(int index) {
        selectedColor = index;
        for (int i = 0; i < swatches.length; i++) {
            if (swatches[i] != null) {
                swatches[i].setStroke(i == index ? Color.WHITE : Color.TRANSPARENT);
            }
        }
    }

    private static TextField field(String value, String prompt) {
        TextField f = new TextField(value);
        f.setPromptText(prompt);
        f.getStyleClass().add("field");
        return f;
    }

    private static VBox labeled(String label, Node node) {
        Label l = new Label(label.toUpperCase());
        l.getStyleClass().add("field-label");
        VBox box = new VBox(5, l, node);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    static Button button(String text, boolean magenta) {
        Button b = new Button(text);
        b.getStyleClass().add("neon-button");
        if (magenta) {
            b.getStyleClass().add("magenta");
        }
        b.setFocusTraversable(false);
        return b;
    }
}
