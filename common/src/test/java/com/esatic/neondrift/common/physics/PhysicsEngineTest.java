package com.esatic.neondrift.common.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.model.Ship;
import org.junit.jupiter.api.Test;

class PhysicsEngineTest {

    private static final double DT = GameConstants.TICK_DT;
    private static final InputState THRUST = new InputState(true, false, false, false, false);
    private static final InputState LEFT = new InputState(false, true, false, false, false);
    private static final InputState RIGHT = new InputState(false, false, true, false, false);

    @Test
    void thrustAcceleratesInFacingDirection() {
        Ship s = new Ship(1, 500, 500, 0); // regarde vers la droite
        PhysicsEngine.stepShip(s, THRUST, DT);
        assertTrue(s.vx > 0, "doit accélérer vers la droite");
        assertEquals(0, s.vy, 1e-9);
    }

    @Test
    void thrustUpwardWhenAngleIsMinusHalfPi() {
        Ship s = new Ship(1, 500, 500, -Math.PI / 2);
        PhysicsEngine.stepShip(s, THRUST, DT);
        assertTrue(s.vy < 0, "vers le haut = y négatif");
    }

    @Test
    void inertiaKeepsShipMovingWithoutInput() {
        Ship s = new Ship(1, 500, 500, 0);
        s.vx = 300;
        double x0 = s.x;
        for (int i = 0; i < 30; i++) {
            PhysicsEngine.stepShip(s, InputState.NONE, DT);
        }
        assertTrue(s.x > x0 + 100, "le vaisseau continue de glisser");
        assertTrue(s.vx < 300 && s.vx > 200, "léger amortissement seulement");
    }

    @Test
    void rotationIsSymmetricAndIndependentOfThrust() {
        Ship a = new Ship(1, 0, 0, 1.0);
        Ship b = new Ship(2, 0, 0, 1.0);
        PhysicsEngine.stepShip(a, RIGHT, DT);
        PhysicsEngine.stepShip(b, LEFT, DT);
        double delta = GameConstants.SHIP_ROTATION_SPEED * DT;
        assertEquals(1.0 + delta, a.angle, 1e-9);
        assertEquals(1.0 - delta, b.angle, 1e-9);
    }

    @Test
    void speedIsCapped() {
        Ship s = new Ship(1, 500, 500, 0);
        for (int i = 0; i < 600; i++) {
            PhysicsEngine.stepShip(s, THRUST, DT);
        }
        assertTrue(s.speed() <= GameConstants.SHIP_MAX_SPEED + 1e-6);
    }

    @Test
    void worldWrapsAroundBothAxes() {
        Ship s = new Ship(1, GameConstants.WORLD_WIDTH - 1, 1, 0);
        s.vx = 600;
        s.vy = -600;
        PhysicsEngine.stepShip(s, InputState.NONE, DT);
        assertTrue(s.x >= 0 && s.x < 20, "réapparait à gauche : " + s.x);
        assertTrue(s.y > GameConstants.WORLD_HEIGHT - 20 && s.y < GameConstants.WORLD_HEIGHT,
                "réapparait en bas : " + s.y);
    }

    @Test
    void physicsIsFrameRateIndependent() {
        Ship a = new Ship(1, 100, 100, 0);
        Ship b = new Ship(2, 100, 100, 0);
        for (int i = 0; i < 60; i++) {
            PhysicsEngine.stepShip(a, THRUST, 1.0 / 60);
        }
        for (int i = 0; i < 120; i++) {
            PhysicsEngine.stepShip(b, THRUST, 1.0 / 120);
        }
        assertEquals(a.vx, b.vx, a.vx * 0.02, "vitesses proches à ±2 %");
    }

    @Test
    void wrapHandlesNegativesAndShortestDelta() {
        assertEquals(90, WorldWrap.wrap(-10, 100), 1e-9);
        assertEquals(10, WorldWrap.wrap(110, 100), 1e-9);
        assertEquals(-20, WorldWrap.shortestDelta(10, 90, 100), 1e-9);
        assertEquals(20, WorldWrap.shortestDelta(90, 10, 100), 1e-9);
    }
}
