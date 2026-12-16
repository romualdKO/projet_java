package com.esatic.neondrift.client.game;

import com.esatic.neondrift.client.render.Palette;
import com.esatic.neondrift.client.view.AsteroidView;
import com.esatic.neondrift.client.view.BulletView;
import com.esatic.neondrift.client.view.GameView;
import com.esatic.neondrift.client.view.RenderState;
import com.esatic.neondrift.client.view.ShipView;
import com.esatic.neondrift.common.ai.BotController;
import com.esatic.neondrift.common.ai.Difficulty;
import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.model.Ship;
import com.esatic.neondrift.common.protocol.Message.ScoreEntry;
import com.esatic.neondrift.common.sim.GameListener;
import com.esatic.neondrift.common.sim.World;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Partie locale : le joueur contre 0 à 4 pilotes automatiques, avec le même {@link World} que le serveur.
 * Fin de partie : le joueur est éliminé (défaite) ou tous les pilotes le sont (victoire).
 */
public class SoloGame implements GameView {

    public static final int PLAYER_ID = 1;
    public static final int MAX_BOTS = 4;
    private static final int INITIAL_ASTEROIDS = 8;
    private static final String[] BOT_NAMES = {"ALPHA", "BRAVO", "CHARLIE", "DELTA"};

    private final GameListener listener;
    private final String playerName;
    private final int playerColor;
    private final int botCount;
    private final Difficulty difficulty;
    private final Map<Integer, BotController> controllers = new LinkedHashMap<>();
    private final Map<Integer, String> names = new HashMap<>();
    private final Map<Integer, Integer> colors = new HashMap<>();
    private final Map<Integer, InputState> inputs = new HashMap<>();
    private final Episode episode;
    private World world;
    private Ship player;
    private double elapsed;

    public SoloGame(GameListener listener, String playerName, int playerColor, int botCount,
                    Difficulty difficulty) {
        this(listener, playerName, playerColor, botCount, difficulty, null);
    }

    /** Partie d'un épisode de l'histoire ({@code episode} nul : partie libre). */
    public SoloGame(GameListener listener, String playerName, int playerColor, int botCount,
                    Difficulty difficulty, Episode episode) {
        this.episode = episode;
        this.listener = listener;
        this.playerName = playerName;
        this.playerColor = playerColor;
        this.botCount = Math.max(0, Math.min(MAX_BOTS, botCount));
        this.difficulty = difficulty;
        restart();
    }

    /** Nouvelle partie avec les mêmes réglages. */
    public final void restart() {
        world = new World(System.nanoTime());
        world.addListener(listener);
        controllers.clear();
        names.clear();
        colors.clear();
        player = world.addShip(PLAYER_ID);
        names.put(PLAYER_ID, playerName);
        colors.put(PLAYER_ID, playerColor);
        int color = playerColor;
        for (int i = 0; i < botCount; i++) {
            color = (color + 1 + i % 2) % Palette.playerCount();
            if (color == playerColor) {
                color = (color + 1) % Palette.playerCount();
            }
            int id = PLAYER_ID + 1 + i;
            Ship bot = world.addShip(id);
            controllers.put(id, new BotController(difficulty, System.nanoTime() + i * 7919L));
            names.put(id, BOT_NAMES[i] + " (IA)");
            colors.put(id, color);
            bot.invulnerable = 2.5;
        }
        elapsed = 0;
        world.spawnInitialAsteroids(episode == null ? INITIAL_ASTEROIDS : episode.rocks());
    }

    public void update(InputState input, double dt) {
        inputs.clear();
        inputs.put(PLAYER_ID, input);
        controllers.forEach((id, c) -> inputs.put(id, c.decide(world, world.ship(id), dt)));
        world.step(inputs, dt);
        elapsed += dt;
    }

    public Episode episode() {
        return episode;
    }

    public int botCount() {
        return botCount;
    }

    @Override
    public RenderState state() {
        List<ShipView> ships = new ArrayList<>(world.ships().size());
        for (Ship s : world.ships()) {
            ships.add(new ShipView(s.id(), names.get(s.id()), colors.get(s.id()), s.x, s.y, s.angle, s.vx, s.vy,
                    s.alive, s.thrusting, s.invulnerable, s.lives, s.score, s.teleportCooldown));
        }
        List<AsteroidView> rocks = new ArrayList<>(world.asteroids().size());
        world.asteroids().forEach(a -> rocks.add(new AsteroidView(a.id(), a.size(), a.x, a.y, a.angle)));
        List<BulletView> bullets = new ArrayList<>(world.bullets().size());
        world.bullets().forEach(b -> bullets.add(new BulletView(b.id(), b.x, b.y, b.vx, b.vy)));
        return new RenderState(ships, rocks, bullets, PLAYER_ID);
    }

    @Override
    public boolean isGameOver() {
        return player.isEliminated() || episodeDone() || botCount > 0 && allBotsEliminated();
    }

    /** Vrai si le joueur a gagné : il survit et tous les pilotes automatiques sont éliminés. */
    public boolean playerWon() {
        return !player.isEliminated() && (episodeDone() || botCount > 0 && allBotsEliminated());
    }

    private boolean episodeDone() {
        return episode != null && objectiveProgress() >= 1;
    }

    @Override
    public String objective() {
        return episode == null ? null : episode.objectiveText();
    }

    @Override
    public double objectiveProgress() {
        if (episode == null) {
            return 0;
        }
        double v = episode.goal() == Episode.Goal.SCORE ? player.score : elapsed;
        return Math.min(1, v / episode.target());
    }

    private boolean allBotsEliminated() {
        return controllers.keySet().stream().allMatch(id -> world.ship(id).isEliminated());
    }

    /** Classement final (score décroissant). */
    public List<ScoreEntry> scores() {
        List<ScoreEntry> list = new ArrayList<>();
        for (Ship s : world.ships()) {
            list.add(new ScoreEntry(s.id(), names.get(s.id()), colors.get(s.id()), s.score));
        }
        list.sort(Comparator.comparingInt(ScoreEntry::score).reversed());
        return list;
    }
}
