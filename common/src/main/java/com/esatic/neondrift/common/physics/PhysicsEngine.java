package com.esatic.neondrift.common.physics;

import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.model.Ship;

/**
 * Physique pure (sans état, sans dépendance graphique) : utilisée à l'identique par le serveur
 * (autorité) et par le client (prédiction locale), ce qui garantit des résultats cohérents.
 */
public final class PhysicsEngine {

    private PhysicsEngine() { }

    /** Fait avancer un vaisseau de {@code dt} secondes selon les entrées données. */
    public static void stepShip(Ship ship, InputState in, double dt) {
        // Rotation
        double turn = 0;
        if (in.left()) {
            turn -= 1;
        }
        if (in.right()) {
            turn += 1;
        }
        ship.angle = WorldWrap.wrap(ship.angle + turn * GameConstants.SHIP_ROTATION_SPEED * dt, 2 * Math.PI);

        // Propulsion (accélération dans la direction du nez)
        if (in.thrust()) {
            ship.vx += Math.cos(ship.angle) * GameConstants.SHIP_THRUST * dt;
            ship.vy += Math.sin(ship.angle) * GameConstants.SHIP_THRUST * dt;
        }

        // Amortissement exponentiel, indépendant du pas de temps
        double damping = Math.exp(-GameConstants.SHIP_DRAG * dt);
        ship.vx *= damping;
        ship.vy *= damping;

        // Plafond de vitesse
        double speed = ship.speed();
        if (speed > GameConstants.SHIP_MAX_SPEED) {
            double k = GameConstants.SHIP_MAX_SPEED / speed;
            ship.vx *= k;
            ship.vy *= k;
        }

        // Intégration + monde torique
        ship.x = WorldWrap.wrap(ship.x + ship.vx * dt, GameConstants.WORLD_WIDTH);
        ship.y = WorldWrap.wrap(ship.y + ship.vy * dt, GameConstants.WORLD_HEIGHT);
    }
}
