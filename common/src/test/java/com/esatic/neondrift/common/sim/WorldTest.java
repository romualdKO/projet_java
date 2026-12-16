package com.esatic.neondrift.common.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.model.Asteroid;
import com.esatic.neondrift.common.model.Bullet;
import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.model.Ship;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WorldTest {

    private static final double DT = GameConstants.TICK_DT;
    private static final Map<Integer, InputState> NO_INPUT = Map.of();

    private World world;
    private Ship ship;

    @BeforeEach
    void setUp() {
        world = new World(1234);
        world.setAutoSpawn(false);
        ship = world.addShip(1);
        ship.invulnerable = 0;
        ship.x = 500;
        ship.y = 500;
    }

    private Asteroid rockAt(int size, double x, double y) {
        Asteroid a = world.factory().asteroid(size, x, y, 0, 0);
        a.spin = 0;
        world.asteroids().add(a);
        return a;
    }

    private void bulletAt(double x, double y) {
        world.bullets().add(new Bullet(999, ship.id(), x, y, 0, 0, 1));
    }

    private Map<Integer, InputState> input(boolean fire, boolean teleport) {
        return Map.of(ship.id(), new InputState(false, false, false, fire, teleport));
    }

    // ---------------------------------------------------------------- balle / rocher

    @Test
    void bulletSplitsLargeAsteroidIntoMediumFragmentsAndScores() {
        Asteroid big = rockAt(3, 1200, 600);
        bulletAt(1200, 600);
        world.step(NO_INPUT, DT);

        assertFalse(world.asteroids().contains(big));
        assertTrue(world.asteroids().size() >= 2 && world.asteroids().size() <= 3);
        assertTrue(world.asteroids().stream().allMatch(a -> a.size() == 2));
        assertTrue(world.bullets().isEmpty(), "la balle est consommée");
        assertEquals(GameConstants.ASTEROID_SCORE[2], ship.score);
    }

    @Test
    void smallAsteroidVanishesWithoutFragments() {
        rockAt(1, 1200, 600);
        bulletAt(1200, 600);
        world.step(NO_INPUT, DT);
        assertTrue(world.asteroids().isEmpty());
        assertEquals(GameConstants.ASTEROID_SCORE[0], ship.score);
    }

    @Test
    void bulletMissesDistantAsteroid() {
        Asteroid a = rockAt(2, 1200, 600);
        bulletAt(200, 200);
        world.step(NO_INPUT, DT);
        assertTrue(world.asteroids().contains(a));
        assertEquals(1, world.bullets().size());
    }

    @Test
    void fragmentsConserveParentMomentumDirection() {
        Asteroid big = rockAt(3, 1200, 600);
        big.vx = 100;
        bulletAt(1200, 600);
        world.step(NO_INPUT, DT);
        double meanVx = world.asteroids().stream().mapToDouble(a -> a.vx).average().orElse(0);
        assertTrue(meanVx > 40, "les fragments dérivent globalement comme le parent : " + meanVx);
    }

    // ---------------------------------------------------------------- tirs entre vaisseaux

    @Test
    void bulletDestroysAnotherShipAndScoresForTheShooter() {
        Ship victim = world.addShip(2);
        victim.invulnerable = 0;
        victim.x = 900;
        victim.y = 700;
        world.bullets().add(new Bullet(998, ship.id(), 900, 700, 0, 0, 1));
        world.step(NO_INPUT, DT);
        assertFalse(victim.alive);
        assertEquals(GameConstants.SHIP_LIVES - 1, victim.lives);
        assertEquals(GameConstants.PVP_KILL_SCORE, ship.score);
        assertTrue(world.bullets().isEmpty());
    }

    @Test
    void bulletNeverHurtsItsOwner() {
        world.bullets().add(new Bullet(997, ship.id(), ship.x, ship.y, 0, 0, 1));
        world.step(NO_INPUT, DT);
        assertTrue(ship.alive);
        assertEquals(1, world.bullets().size());
    }

    @Test
    void invulnerableShipIsNotHitByBullets() {
        Ship other = world.addShip(2);
        other.x = 900;
        other.y = 700;
        other.invulnerable = 2;
        world.bullets().add(new Bullet(996, ship.id(), 900, 700, 0, 0, 1));
        world.step(NO_INPUT, DT);
        assertTrue(other.alive);
        assertEquals(0, ship.score);
    }

    @Test
    void pvpCanBeDisabled() {
        world.setPvp(false);
        Ship victim = world.addShip(2);
        victim.invulnerable = 0;
        victim.x = 900;
        victim.y = 700;
        world.bullets().add(new Bullet(995, ship.id(), 900, 700, 0, 0, 1));
        world.step(NO_INPUT, DT);
        assertTrue(victim.alive);
    }

    // ---------------------------------------------------------------- vaisseau / rocher

    @Test
    void shipCollisionExplodesRockAndCostsALife() {
        Asteroid a = rockAt(2, ship.x, ship.y);
        world.step(NO_INPUT, DT);
        assertFalse(world.asteroids().contains(a), "le rocher éclate");
        assertEquals(GameConstants.SHIP_LIVES - 1, ship.lives);
        assertFalse(ship.alive);
    }

    @Test
    void invulnerableShipSurvivesButStillShattersRock() {
        ship.invulnerable = 2;
        Asteroid a = rockAt(2, ship.x, ship.y);
        world.step(NO_INPUT, DT);
        assertFalse(world.asteroids().contains(a));
        assertEquals(GameConstants.SHIP_LIVES, ship.lives);
        assertTrue(ship.alive);
    }

    @Test
    void shipRespawnsAfterDelayWithShield() {
        rockAt(1, ship.x, ship.y);
        world.step(NO_INPUT, DT);
        assertFalse(ship.alive);
        for (int i = 0; i < (GameConstants.RESPAWN_DELAY + 0.2) / DT; i++) {
            world.step(NO_INPUT, DT);
        }
        assertTrue(ship.alive);
        assertTrue(ship.invulnerable > 0);
    }

    @Test
    void lastLifeLostEliminatesShipAndEndsGame() {
        ship.lives = 1;
        rockAt(1, ship.x, ship.y);
        world.step(NO_INPUT, DT);
        assertTrue(ship.isEliminated());
        assertTrue(world.isGameOver());
        for (int i = 0; i < 600; i++) {
            world.step(NO_INPUT, DT);
        }
        assertFalse(ship.alive, "ne réapparait pas");
    }

    // ---------------------------------------------------------------- tir

    @Test
    void firingIsLimitedByCooldown() {
        for (int i = 0; i < 6; i++) { // 0,1 s < cooldown de 0,18 s
            world.step(input(true, false), DT);
        }
        assertEquals(1, world.bullets().size());
        for (int i = 0; i < 24; i++) { // au total 0,5 s
            world.step(input(true, false), DT);
        }
        assertTrue(world.bullets().size() >= 2 && world.bullets().size() <= 3);
    }

    @Test
    void bulletsInheritShipVelocityAndExpire() {
        ship.angle = 0;
        ship.vx = 100;
        world.step(input(true, false), DT);
        Bullet b = world.bullets().get(0);
        assertTrue(b.vx > GameConstants.BULLET_SPEED, "vitesse balle + vaisseau");
        for (int i = 0; i < (GameConstants.BULLET_LIFE + 0.1) / DT; i++) {
            world.step(NO_INPUT, DT);
        }
        assertTrue(world.bullets().isEmpty());
    }

    @Test
    void deadShipCannotFire() {
        ship.alive = false;
        world.step(input(true, false), DT);
        assertTrue(world.bullets().isEmpty());
    }

    // ---------------------------------------------------------------- téléportation

    @Test
    void teleportMovesShipToSafePointAndStartsCooldown() {
        for (int i = 0; i < 6; i++) {
            rockAt(3, 300 + i * 250, 500 + (i % 2) * 300);
        }
        double fromX = ship.x;
        double fromY = ship.y;
        AtomicInteger events = new AtomicInteger();
        world.addListener(new GameListener() {
            @Override
            public void onTeleport(Ship s, double fx, double fy) {
                events.incrementAndGet();
                assertEquals(fromX, fx, 1e-9);
                assertEquals(fromY, fy, 1e-9);
            }
        });

        world.step(input(false, true), DT);

        assertEquals(1, events.get());
        assertTrue(ship.x != fromX || ship.y != fromY);
        assertTrue(ship.teleportCooldown > GameConstants.TELEPORT_COOLDOWN - 0.1);
        assertTrue(world.clearanceAt(ship.x, ship.y, ship) >= GameConstants.TELEPORT_SAFE_DISTANCE,
                "arrivée dégagée");
    }

    @Test
    void teleportIsBlockedDuringCooldown() {
        world.step(input(false, true), DT);
        double x = ship.x;
        double y = ship.y;
        world.step(input(false, true), DT);
        assertEquals(x, ship.x, 1e-9);
        assertEquals(y, ship.y, 1e-9);
    }

    // ---------------------------------------------------------------- apparition & déterminisme

    @Test
    void worldTopsUpAsteroidsWhenBelowTarget() {
        world.setAutoSpawn(true);
        for (int i = 0; i < 60 * 20; i++) {
            world.step(NO_INPUT, DT);
            ship.invulnerable = 5; // on ne s'intéresse qu'à la population
            ship.alive = true;
        }
        assertTrue(world.asteroids().size() >= GameConstants.ASTEROID_TARGET_COUNT - 1);
    }

    @Test
    void sameSeedGivesSameWorld() {
        World a = new World(7);
        World b = new World(7);
        a.spawnInitialAsteroids(6);
        b.spawnInitialAsteroids(6);
        for (int i = 0; i < 6; i++) {
            assertEquals(a.asteroids().get(i).x, b.asteroids().get(i).x, 0);
            assertEquals(a.asteroids().get(i).size(), b.asteroids().get(i).size());
        }
        assertNotEquals(0, a.asteroids().size());
    }
}
