package com.esatic.neondrift.client.game;

import com.esatic.neondrift.client.view.AsteroidView;
import com.esatic.neondrift.client.view.BulletView;
import com.esatic.neondrift.client.view.GameView;
import com.esatic.neondrift.client.view.RenderState;
import com.esatic.neondrift.client.view.ShipView;
import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.physics.WorldWrap;
import com.esatic.neondrift.common.sim.World;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Décor animé des menus : des rochers qui dérivent, et une « vitrine » de vaisseaux (celui du joueur dans le menu,
 * ceux de tous les pilotes dans le lobby) que la caméra contourne lentement.
 */
public class AttractGame implements GameView {

    private static final double SPACING = 130;

    private final World world = new World(2024);
    private final List<int[]> pilots = new ArrayList<>(); // {couleur}
    private final List<String> pilotNames = new ArrayList<>();
    private double acc;
    private double clock;

    public AttractGame() {
        world.spawnInitialAsteroids(11);
        showcase(List.of("PILOTE"), List.of(0));
    }

    /** Remplace la vitrine par ces pilotes (noms et indices de couleur), alignés côte à côte. */
    public void showcase(List<String> names, List<Integer> colors) {
        pilots.clear();
        pilotNames.clear();
        for (int i = 0; i < names.size(); i++) {
            pilots.add(new int[] {colors.get(i)});
            pilotNames.add(names.get(i));
        }
    }

    /** Fait avancer le décor ; {@code dt} est le temps réel écoulé. */
    public void update(double dt) {
        clock += dt;
        // les rochers sont repoussés doucement hors de la zone de la vitrine
        double cx = GameConstants.WORLD_WIDTH / 2;
        double cy = GameConstants.WORLD_HEIGHT / 2;
        for (var a : world.asteroids()) {
            double dx = WorldWrap.shortestDelta(cx, a.x, GameConstants.WORLD_WIDTH);
            double dy = WorldWrap.shortestDelta(cy, a.y, GameConstants.WORLD_HEIGHT);
            double dist = Math.max(1, Math.hypot(dx, dy));
            if (dist < 360 + a.radius()) {
                a.vx += dx / dist * 500 * dt;
                a.vy += dy / dist * 500 * dt;
            }
        }
        acc += dt;
        while (acc >= GameConstants.TICK_DT) {
            world.step(Map.of(), GameConstants.TICK_DT);
            acc -= GameConstants.TICK_DT;
        }
    }

    @Override
    public RenderState state() {
        List<AsteroidView> rocks = new ArrayList<>();
        world.asteroids().forEach(a -> rocks.add(new AsteroidView(a.id(), a.size(), a.x, a.y, a.angle)));
        List<ShipView> ships = new ArrayList<>();
        int n = pilots.size();
        double cx = GameConstants.WORLD_WIDTH / 2;
        double cy = GameConstants.WORLD_HEIGHT / 2;
        for (int i = 0; i < n; i++) {
            double offset = (i - (n - 1) / 2.0) * SPACING;
            double bob = Math.sin(clock * 1.3 + i * 1.1) * 6; // léger flottement
            ships.add(new ShipView(-(i + 1), pilotNames.get(i), pilots.get(i)[0], cx + offset, cy + bob, 0, 0, 0,
                    true, true, 0, 3, 0, 0));
        }
        return new RenderState(ships, rocks, List.<BulletView>of(), Integer.MIN_VALUE);
    }

    @Override
    public boolean isGameOver() {
        return false;
    }
}
