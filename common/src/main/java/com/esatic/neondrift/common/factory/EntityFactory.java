package com.esatic.neondrift.common.factory;

import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.model.Asteroid;
import com.esatic.neondrift.common.model.Bullet;
import com.esatic.neondrift.common.model.Ship;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Fabrique centralisée des entités (pattern Factory) : attribue les identifiants et les valeurs initiales. */
public class EntityFactory {

    private final Random rnd;
    private int nextId = 1;

    public EntityFactory(Random rnd) {
        this.rnd = rnd;
    }

    public int nextId() {
        return nextId++;
    }

    /** Taille aléatoire pondérée : beaucoup de gros rochers, peu de petits. */
    public int randomSize() {
        double r = rnd.nextDouble();
        return r < 0.5 ? 3 : r < 0.85 ? 2 : 1;
    }

    public Asteroid asteroid(int size, double x, double y, double vx, double vy) {
        double spin = (rnd.nextDouble() * 2 - 1) * 1.4;
        return new Asteroid(nextId(), size, x, y, vx, vy, spin, AsteroidShapeGenerator.generate(rnd, size));
    }

    /** Rocher dérivant dans une direction quelconque avec un léger biais vers la gauche (« défilement »). */
    public Asteroid driftingAsteroid(int size, double x, double y) {
        double dir = rnd.nextDouble() * Math.PI * 2;
        double speed = 40 + rnd.nextDouble() * 70;
        return asteroid(size, x, y, Math.cos(dir) * speed - 40, Math.sin(dir) * speed);
    }

    /** Fragments issus de l'éclatement d'un rocher : 2 ou 3 pour un gros, 2 pour un moyen, aucun pour un petit. */
    public List<Asteroid> fragments(Asteroid parent) {
        List<Asteroid> out = new ArrayList<>();
        if (parent.size() <= 1) {
            return out;
        }
        int count = parent.size() == 3 ? 2 + rnd.nextInt(2) : 2;
        double base = rnd.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            double dir = base + i * (Math.PI * 2 / count) + (rnd.nextDouble() - 0.5) * 0.5;
            double push = 70 + rnd.nextDouble() * 90;
            double off = parent.radius() * 0.3;
            out.add(asteroid(parent.size() - 1,
                    parent.x + Math.cos(dir) * off, parent.y + Math.sin(dir) * off,
                    parent.vx + Math.cos(dir) * push, parent.vy + Math.sin(dir) * push));
        }
        return out;
    }

    /** Balle tirée depuis le nez du vaisseau, qui hérite de sa vitesse. */
    public Bullet bullet(Ship ship) {
        double c = Math.cos(ship.angle);
        double s = Math.sin(ship.angle);
        return new Bullet(nextId(), ship.id(),
                ship.x + c * GameConstants.SHIP_NOSE, ship.y + s * GameConstants.SHIP_NOSE,
                ship.vx + c * GameConstants.BULLET_SPEED, ship.vy + s * GameConstants.BULLET_SPEED,
                GameConstants.BULLET_LIFE);
    }
}
