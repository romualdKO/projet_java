package com.esatic.neondrift.client;

import com.esatic.neondrift.client.game.AttractGame;
import com.esatic.neondrift.client.game.Episode;
import com.esatic.neondrift.client.ui.StoryScreen;
import com.esatic.neondrift.client.game.InputHandler;
import com.esatic.neondrift.client.game.SoloGame;
import com.esatic.neondrift.client.net.NetGame;
import com.esatic.neondrift.client.render.Effects;
import com.esatic.neondrift.client.render3d.GameRenderer;
import com.esatic.neondrift.client.ui.GameOverScreen;
import com.esatic.neondrift.client.ui.LobbyScreen;
import com.esatic.neondrift.client.ui.MenuScreen;
import com.esatic.neondrift.client.ui.OptionsScreen;
import com.esatic.neondrift.client.ui.PauseScreen;
import com.esatic.neondrift.client.ui.ScreenHost;
import com.esatic.neondrift.client.view.GameView;
import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.ai.Difficulty;
import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.protocol.PlayerInfo;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

/**
 * Fenêtre principale et machine à états de l'application : menu, partie solo, partie en ligne.
 * La simulation avance à pas fixe (accumulateur) ; le rendu se fait à chaque rafraîchissement d'écran.
 *
 * <p>Options de développement : {@code --solo}, {@code --autoplay} (entrées scriptées),
 * {@code --online=hôte:port}, {@code --name=pseudo}, {@code --autoready}, {@code --chase},
 * {@code --shot=chemin.png} (capture puis sortie) et {@code --shot-delay=secondes}.
 */
public class App extends Application {

    private enum Mode { MENU, SOLO, ONLINE }

    private final Effects effects = new Effects();
    private final AttractGame attract = new AttractGame();
    private final ScreenHost screens = new ScreenHost();
    private final InputHandler input = new InputHandler();
    private GameRenderer renderer;
    private Mode mode = Mode.MENU;
    private SoloGame solo;
    private boolean soloOverShown;
    private NetGame net;
    private NetGame.Phase shownPhase;
    private LobbyScreen lobbyScreen;
    private boolean autoplay;
    private boolean autoready;
    private String playerName = "Pilote";
    private int soloColor;
    private int soloBots = 0;
    private Difficulty soloDifficulty = Difficulty.NORMAL;
    private boolean paused;
    private int episodeIndex = -1;
    private boolean briefing;
    private java.util.List<PlayerInfo> lastLobby;

    @Override
    public void start(Stage stage) {
        List<String> args = getParameters().getRaw();
        autoplay = args.contains("--autoplay");
        autoready = args.contains("--autoready");
        String shotPath = option(args, "--shot=");
        double shotDelay = shotPath == null ? 0 : Double.parseDouble(orDefault(option(args, "--shot-delay="), "3"));
        playerName = orDefault(option(args, "--name="), "Pilote");
        soloBots = Integer.parseInt(orDefault(option(args, "--bots="), "0"));
        soloDifficulty = Difficulty.parse(orDefault(option(args, "--difficulty="), "normal"));

        com.esatic.neondrift.client.audio.Sound.get().startMusic();
        renderer = new GameRenderer(effects);
        StackPane stack = new StackPane(renderer.root(), screens);
        Scene scene = new Scene(stack, 1280, 720, Color.web("#02030a"));
        scene.getStylesheets().add(App.class.getResource("/css/neon.css").toExternalForm());
        input.attach(scene);
        if (args.contains("--chase")) {
            renderer.camera().toggleChase();
        }

        String online = option(args, "--online=");
        if (online != null) {
            String[] hp = online.split(":");
            startOnline(playerName, hp[0], hp.length > 1 ? Integer.parseInt(hp[1]) : 5555, 1);
        } else if (args.contains("--story")) {
            startEpisode(Integer.parseInt(orDefault(option(args, "--episode="), "0")));
        } else if (args.contains("--options")) {
            showMenu(null);
            screens.show(new OptionsScreen(input.bindings(), input.gamepad(), input::captureNextKey,
                    () -> showMenu(null)));
        } else if (args.contains("--solo") || autoplay) {
            startSolo(playerName, soloColor, soloBots, soloDifficulty);
        } else {
            showMenu(null);
        }

        AnimationTimer loop = new AnimationTimer() {
            private long last = 0;
            private double accumulator = 0;
            private double fps = 60;
            private double clock = 0;
            private boolean shotTaken;

            @Override
            public void handle(long now) {
                if (last == 0) {
                    last = now;
                    return;
                }
                double frame = Math.min((now - last) / 1e9, 0.1); // évite la spirale de la mort
                last = now;
                clock += frame;
                fps += (1.0 / Math.max(frame, 1e-6) - fps) * 0.05;

                if (input.consumeCameraToggle()) {
                    renderer.camera().toggleChase();
                }
                if (input.consumeEscape() && canPause()) {
                    setPaused(!paused);
                }
                input.consumeRestart();

                accumulator += frame;
                InputState in = autoplay ? script(clock) : input.current();
                GameView view = frameFor(in, frame);
                if (mode == Mode.SOLO && !paused || mode == Mode.ONLINE && net != null
                        && net.phase() == NetGame.Phase.PLAYING) {
                    while (accumulator >= GameConstants.TICK_DT) {
                        tick(in);
                        accumulator -= GameConstants.TICK_DT;
                    }
                } else {
                    accumulator = 0;
                }
                renderer.camera().setShowcase(view == attract);
                renderer.render(view, frame, fps, view != attract);

                if (shotPath != null && !shotTaken && clock >= shotDelay) {
                    shotTaken = true;
                    save(scene, shotPath);
                    Platform.exit();
                }
            }
        };
        loop.start();

        stage.setTitle("NEON DRIFT");
        stage.setScene(scene);
        stage.setMinWidth(800);
        stage.setMinHeight(480);
        stage.setOnCloseRequest(e -> {
            com.esatic.neondrift.client.audio.Sound.get().stopMusic();
            if (net != null) {
                net.leave();
            }
        });
        stage.show();
    }

    // ------------------------------------------------------------------ boucle

    private void tick(InputState in) {
        if (mode == Mode.SOLO) {
            solo.update(in, GameConstants.TICK_DT);
        } else {
            net.tick(in);
        }
    }

    /** Fait avancer ce qui dépend du temps réel, gère les changements d'écran, et choisit la source du rendu. */
    private GameView frameFor(InputState in, double frameDt) {
        switch (mode) {
            case SOLO -> {
                if (solo.isGameOver() && !soloOverShown) {
                    soloOverShown = true;
                    if (episodeIndex >= 0) {
                        showEpisodeResult();
                    } else {
                        screens.show(new GameOverScreen(solo.playerWon(), solo.scores(), SoloGame.PLAYER_ID,
                                "REJOUER", () -> startSolo(playerName, soloColor, soloBots, soloDifficulty),
                                () -> showMenu(null)));
                    }
                }
                return solo;
            }
            case ONLINE -> {
                net.pump();
                NetGame.Phase phase = net.phase();
                if (phase != shownPhase && phase != NetGame.Phase.CONNECTING) {
                    shownPhase = phase;
                    onPhaseChanged(phase);
                }
                if (phase == NetGame.Phase.LOBBY && lobbyScreen != null) {
                    if (!net.lobby().equals(lastLobby)) {
                        lastLobby = net.lobby();
                        attract.showcase(lastLobby.stream().map(PlayerInfo::name).toList(),
                                lastLobby.stream().map(PlayerInfo::color).toList());
                    }
                    lobbyScreen.update(net.lobby(), net.myId(), net.countdown());
                    if (autoready) {
                        net.setReady(true);
                    }
                }
                if (phase == NetGame.Phase.PLAYING || phase == NetGame.Phase.GAME_OVER
                        || phase == NetGame.Phase.RECONNECTING) {
                    return net;
                }
            }
            default -> { }
        }
        attract.update(frameDt);
        return attract;
    }

    private void onPhaseChanged(NetGame.Phase phase) {
        switch (phase) {
            case LOBBY -> {
                lobbyScreen = new LobbyScreen(net.serverText(), net::setReady, () -> showMenu(null));
                lastLobby = null;
                screens.show(lobbyScreen);
            }
            case PLAYING -> screens.clear();
            case GAME_OVER -> screens.show(new GameOverScreen(net.scores(), net.myId(), "REJOUER", () -> {
                net.backToLobby();
                net.setReady(true);
            }, () -> showMenu(null)));
            case RECONNECTING -> {
                Label l = new Label("Connexion perdue… tentative de reconnexion");
                l.getStyleClass().addAll("panel", "panel-title");
                screens.show(l);
            }
            case FAILED -> showMenu(net.error().isEmpty() ? "Connexion impossible" : net.error());
            default -> { }
        }
    }

    // ------------------------------------------------------------------ changements de mode

    private void showMenu(String error) {
        if (net != null) {
            net.leave();
            net = null;
        }
        mode = Mode.MENU;
        shownPhase = null;
        paused = false;
        episodeIndex = -1;
        briefing = false;
        attract.showcase(List.of(playerName), List.of(soloColor));
        MenuScreen menu = new MenuScreen(new MenuScreen.Actions() {
            @Override
            public void solo(String name, int color, int bots, Difficulty difficulty) {
                startSolo(name, color, bots, difficulty);
            }

            @Override
            public void connect(String name, String host, int port, int color) {
                playerName = name;
                startOnline(name, host, port, color);
            }

            @Override
            public void story(String name, int color) {
                playerName = name;
                soloColor = color;
                startEpisode(0);
            }

            @Override
            public void options() {
                screens.show(new OptionsScreen(input.bindings(), input.gamepad(), input::captureNextKey,
                        () -> showMenu(null)));
            }

            @Override
            public void quit() {
                Platform.exit();
            }
        }, playerName);
        screens.show(menu);
        if (error != null) {
            menu.showOnlineWith(error);
        }
    }

    /** Briefing narratif puis partie de l'épisode {@code index} de la campagne. */
    private void startEpisode(int index) {
        episodeIndex = index;
        Episode ep = Episode.CAMPAIGN.get(index);
        solo = new SoloGame(effects, playerName, soloColor, 0, soloDifficulty, ep);
        soloOverShown = false;
        mode = Mode.SOLO;
        paused = true;
        briefing = true;
        screens.show(new StoryScreen("ÉPISODE " + (index + 1) + " / " + Episode.CAMPAIGN.size(), ep.title(),
                ep.briefing(), ep.objectiveText(), "DÉCOLLER", () -> {
                    briefing = false;
                    paused = false;
                    screens.clear();
                }, "MENU PRINCIPAL", () -> showMenu(null)));
    }

    private void showEpisodeResult() {
        Episode ep = Episode.CAMPAIGN.get(episodeIndex);
        int n = Episode.CAMPAIGN.size();
        if (!solo.playerWon()) {
            screens.show(new StoryScreen("MISSION ÉCHOUÉE", "Votre vaisseau est détruit",
                    "L'« Aube » se disloque dans le noir. Mais les pilotes d'Orion ne renoncent jamais : "
                            + "recommencez l'épisode.", ep.objectiveText(), "RÉESSAYER",
                    () -> startEpisode(episodeIndex), "MENU PRINCIPAL", () -> showMenu(null)));
        } else if (episodeIndex + 1 < n) {
            screens.show(new StoryScreen("ÉPISODE " + (episodeIndex + 1) + " TERMINÉ", ep.title(), ep.success(),
                    null, "ÉPISODE SUIVANT", () -> startEpisode(episodeIndex + 1),
                    "MENU PRINCIPAL", () -> showMenu(null)));
        } else {
            screens.show(new StoryScreen("FIN", "Les Veilleurs d'Orion", ep.success()
                    + "  Merci d'avoir joué.", null, "REJOUER LA CAMPAGNE", () -> startEpisode(0),
                    "MENU PRINCIPAL", () -> showMenu(null)));
        }
    }

    private boolean canPause() {
        if (mode == Mode.SOLO) {
            return !solo.isGameOver() && !briefing;
        }
        return mode == Mode.ONLINE && net != null && net.phase() == NetGame.Phase.PLAYING;
    }

    private void setPaused(boolean on) {
        paused = on;
        if (on) {
            screens.show(new PauseScreen(mode == Mode.SOLO, () -> setPaused(false),
                    () -> renderer.camera().toggleChase(),
                    () -> screens.show(new OptionsScreen(input.bindings(), input.gamepad(), input::captureNextKey,
                            () -> setPaused(true))),
                    () -> showMenu(null)));
        } else {
            screens.clear();
        }
    }

    private void startSolo(String name, int color, int bots, Difficulty difficulty) {
        playerName = name;
        soloColor = color;
        soloBots = bots;
        soloDifficulty = difficulty;
        paused = false;
        episodeIndex = -1;
        briefing = false;
        solo = new SoloGame(effects, name, color, bots, difficulty);
        soloOverShown = false;
        mode = Mode.SOLO;
        screens.clear();
    }

    private void startOnline(String name, String host, int port, int color) {
        NetGame game = new NetGame(host, port, name.isEmpty() ? "Pilote" : name, color, effects);
        net = game;
        mode = Mode.ONLINE;
        shownPhase = null;
        Thread t = new Thread(() -> {
            try {
                game.connect();
            } catch (IOException e) {
                Platform.runLater(() -> {
                    if (net == game) {
                        showMenu("Connexion impossible (" + host + ":" + port + ") : " + e.getMessage());
                    }
                });
            }
        }, "client-connect");
        t.setDaemon(true);
        t.start();
    }

    // ------------------------------------------------------------------ outils de développement

    /** Entrées scriptées pour les captures automatiques. */
    private static InputState script(double t) {
        boolean thrust = t < 1.6 || t > 4;
        boolean right = t > 0.3 && t < 1.2 || t > 5;
        boolean teleport = t > 2.4 && t < 2.5;
        return new InputState(thrust, false, right, true, teleport);
    }

    private static void save(Scene scene, String path) {
        WritableImage img = scene.snapshot(null);
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                out.setRGB(x, y, img.getPixelReader().getArgb(x, y));
            }
        }
        try {
            javax.imageio.ImageIO.write(out, "png", new File(path));
        } catch (IOException e) {
            throw new IllegalStateException("capture impossible : " + path, e);
        }
    }

    private static String option(List<String> args, String prefix) {
        for (String a : args) {
            if (a.startsWith(prefix)) {
                return a.substring(prefix.length());
            }
        }
        return null;
    }

    private static String orDefault(String v, String d) {
        return v == null ? d : v;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
