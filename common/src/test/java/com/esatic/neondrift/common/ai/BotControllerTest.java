package com.esatic.neondrift.common.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.model.Asteroid;
import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.model.Ship;
import com.esatic.neondrift.common.sim.World;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BotControllerTest {

    private static final double DT = GameConstants.TICK_DT;

    private static World emptyWorld(long seed) {
        World w = new World(seed);
        w.setAutoSpawn(false);
        return w;
    }

    private static Asteroid rock(World w, int size, double x, double y, double vx, double vy) {
        Asteroid a = w.factory().asteroid(size, x, y, vx, vy);
        a.spin = 0;
        w.asteroids().add(a);
        return a;
    }

    @Test
    void firesAtAnAsteroidStraightAhead() {
        World w = emptyWorld(1);
        Ship bot = w.addShip(2);
        bot.x = 500;
        bot.y = 500;
        bot.angle = 0;
        bot.invulnerable = 0;
        rock(w, 2, 900, 500, 0, 0);
        BotController c = new BotController(Difficulty.HARD, 7);
        boolean fired = false;
        for (int i = 0; i < 60 && !fired; i++) {
            fired = c.decide(w, bot, DT).fire();
        }
        assertTrue(fired, "un pilote difficile tire sur une cible alignée");
    }

    @Test
    void turnsTowardATargetOnItsRight() {
        World w = emptyWorld(2);
        Ship bot = w.addShip(2);
        bot.x = 500;
        bot.y = 500;
        bot.angle = 0; // regarde à droite
        bot.invulnerable = 0;
        rock(w, 2, 500, 900, 0, 0); // cible en dessous = sens horaire
        InputState in = new BotController(Difficulty.HARD, 3).decide(w, bot, DT);
        assertTrue(in.right() && !in.left(), "doit tourner dans le sens horaire");
    }

    @Test
    void doesNotFireWhenNothingIsInRange() {
        World w = emptyWorld(3);
        Ship bot = w.addShip(2);
        bot.invulnerable = 0;
        BotController c = new BotController(Difficulty.NORMAL, 1);
        for (int i = 0; i < 120; i++) {
            assertFalse(c.decide(w, bot, DT).fire());
        }
    }

    @Test
    void reactsToAnAsteroidOnACollisionCourse() {
        World w = emptyWorld(4);
        Ship bot = w.addShip(2);
        bot.x = 500;
        bot.y = 500;
        bot.angle = 0;
        bot.invulnerable = 0;
        rock(w, 3, 640, 500, -200, 0); // fonce droit sur le vaisseau, très proche
        InputState in = new BotController(Difficulty.NORMAL, 5).decide(w, bot, DT);
        assertTrue(in.teleport() || in.left() || in.right() || in.thrust(), "ne reste pas passif");
        assertFalse(in.fire(), "esquive d'abord");
    }

    @Test
    void deadShipGetsNoInput() {
        World w = emptyWorld(5);
        Ship bot = w.addShip(2);
        bot.alive = false;
        assertEquals(InputState.NONE, new BotController(Difficulty.HARD, 1).decide(w, bot, DT));
    }

    @Test
    void botScoresPointsAndOutperformsAnIdleShip() {
        int botTotal = 0;
        int idleTotal = 0;
        for (long seed = 1; seed <= 3; seed++) {
            World w = new World(seed);
            Ship bot = w.addShip(2);
            Ship idle = w.addShip(3);
            w.spawnInitialAsteroids(8);
            BotController c = new BotController(Difficulty.NORMAL, seed);
            Map<Integer, InputState> inputs = new HashMap<>();
            for (int i = 0; i < 60 * 40; i++) {
                inputs.put(bot.id(), c.decide(w, bot, DT));
                w.step(inputs, DT);
            }
            botTotal += bot.score;
            idleTotal += idle.score;
        }
        assertTrue(botTotal > 0, "le pilote détruit des rochers : " + botTotal);
        assertTrue(botTotal > idleTotal, "mieux qu'un vaisseau inerte : " + botTotal + " vs " + idleTotal);
    }

    @Test
    void difficultyParsingIsTolerant() {
        assertEquals(Difficulty.HARD, Difficulty.parse("HARD"));
        assertEquals(Difficulty.EASY, Difficulty.parse(" facile "));
        assertEquals(Difficulty.NORMAL, Difficulty.parse("???"));
        assertEquals(Difficulty.NORMAL, Difficulty.parse(null));
    }
}
