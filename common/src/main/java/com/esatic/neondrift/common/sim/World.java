package com.esatic.neondrift.common.sim;

import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.factory.EntityFactory;
import com.esatic.neondrift.common.model.Asteroid;
import com.esatic.neondrift.common.model.Bullet;
import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.model.Ship;
import com.esatic.neondrift.common.physics.CollisionDetector;
import com.esatic.neondrift.common.physics.PhysicsEngine;
import com.esatic.neondrift.common.physics.WorldWrap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Simulation complète d'une partie, sans aucune dépendance graphique ni réseau.
 * Le serveur autoritatif l'exécute à 60 Hz ; en solo, le client l'exécute localement.
 * Ordre d'un tick : vaisseaux -> balles -> rochers -> collisions -> apparition de rochers.
 */
public class World {

    private static final double SPAWN_CLEARANCE = 250;

    private final Random rnd;
    private final EntityFactory factory;
    private final List<Ship> ships = new ArrayList<>();
    private final List<Asteroid> asteroids = new ArrayList<>();
    private final List<Bullet> bullets = new ArrayList<>();
    private final List<GameListener> listeners = new ArrayList<>();
    private boolean autoSpawn = true;
    private boolean pvp = true;
    private double spawnTimer;

    public World(long seed) {
        this.rnd = new Random(seed);
        this.factory = new EntityFactory(rnd);
    }

    // ------------------------------------------------------------------ accès

    public List<Ship> ships() {
        return ships;
    }

    /** Liste modifiable (utile aux tests et au serveur pour restaurer un état). */
    public List<Asteroid> asteroids() {
        return asteroids;
    }

    public List<Bullet> bullets() {
        return bullets;
    }

    public EntityFactory factory() {
        return factory;
    }

    public void addListener(GameListener l) {
        listeners.add(l);
    }

    /** Active ou désactive les tirs entre vaisseaux (activé par défaut). */
    public void setPvp(boolean pvp) {
        this.pvp = pvp;
    }

    /** Vaisseau d'identifiant donné, ou {@code null}. */
    public Ship ship(int id) {
        return shipById(id);
    }

    /** Désactive l'apparition automatique de rochers (tests). */
    public void setAutoSpawn(boolean autoSpawn) {
        this.autoSpawn = autoSpawn;
    }

    /** Élimine définitivement un vaisseau (joueur déconnecté trop longtemps). */
    public void eliminate(int shipId) {
        Ship s = shipById(shipId);
        if (s != null && !s.isEliminated()) {
            s.lives = 0;
            s.alive = false;
            s.thrusting = false;
        }
    }

    /** Vrai quand tous les vaisseaux sont éliminés (et qu'il y en a au moins un). */
    public boolean isGameOver() {
        return !ships.isEmpty() && ships.stream().allMatch(Ship::isEliminated);
    }

    // ------------------------------------------------------------------ initialisation

    /** Ajoute un vaisseau, au centre si l'endroit est dégagé, sinon à un point sûr. */
    public Ship addShip(int id) {
        Ship s = Ship.atCenter(id);
        s.invulnerable = GameConstants.INVULNERABLE_TIME;
        if (clearanceAt(s.x, s.y, null) < SPAWN_CLEARANCE) {
            double[] p = safePoint(null, SPAWN_CLEARANCE);
            s.x = p[0];
            s.y = p[1];
        }
        ships.add(s);
        return s;
    }

    /** Peuple le monde de {@code count} rochers loin du centre. */
    public void spawnInitialAsteroids(int count) {
        double cx = GameConstants.WORLD_WIDTH / 2;
        double cy = GameConstants.WORLD_HEIGHT / 2;
        for (int i = 0; i < count; i++) {
            double x;
            double y;
            do {
                x = rnd.nextDouble() * GameConstants.WORLD_WIDTH;
                y = rnd.nextDouble() * GameConstants.WORLD_HEIGHT;
            } while (CollisionDetector.torusDistance(x, y, cx, cy) < 350);
            asteroids.add(factory.driftingAsteroid(factory.randomSize(), x, y));
        }
    }

    // ------------------------------------------------------------------ simulation

    /** Avance la simulation d'un tick. {@code inputs} : entrées par identifiant de vaisseau. */
    public void step(Map<Integer, InputState> inputs, double dt) {
        for (Ship s : ships) {
            updateShip(s, inputs.getOrDefault(s.id(), InputState.NONE), dt);
        }
        updateBullets(dt);
        for (Asteroid a : asteroids) {
            a.angle += a.spin * dt;
            a.x = WorldWrap.wrap(a.x + a.vx * dt, GameConstants.WORLD_WIDTH);
            a.y = WorldWrap.wrap(a.y + a.vy * dt, GameConstants.WORLD_HEIGHT);
        }
        collideBulletsWithAsteroids();
        collideBulletsWithShips();
        collideShipsWithAsteroids();
        if (autoSpawn) {
            spawnAsteroids(dt);
        }
    }

    private void updateShip(Ship s, InputState in, double dt) {
        if (!s.alive) {
            if (s.lives > 0 && s.respawnTimer > 0) {
                s.respawnTimer -= dt;
                if (s.respawnTimer <= 0) {
                    respawn(s);
                }
            }
            return;
        }
        s.fireCooldown = Math.max(0, s.fireCooldown - dt);
        s.teleportCooldown = Math.max(0, s.teleportCooldown - dt);
        s.invulnerable = Math.max(0, s.invulnerable - dt);

        PhysicsEngine.stepShip(s, in, dt);
        s.thrusting = in.thrust();

        if (in.fire() && s.fireCooldown <= 0) {
            bullets.add(factory.bullet(s));
            s.fireCooldown = GameConstants.FIRE_COOLDOWN;
            fire(l -> l.onShot(s));
        }
        if (in.teleport() && s.teleportCooldown <= 0) {
            teleport(s);
        }
    }

    private void teleport(Ship s) {
        double fromX = s.x;
        double fromY = s.y;
        double[] p = safePoint(s, GameConstants.TELEPORT_SAFE_DISTANCE);
        s.x = p[0];
        s.y = p[1];
        s.teleportCooldown = GameConstants.TELEPORT_COOLDOWN;
        fire(l -> l.onTeleport(s, fromX, fromY));
    }

    private void updateBullets(double dt) {
        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.life -= dt;
            if (b.life <= 0) {
                bullets.remove(i);
                continue;
            }
            b.x = WorldWrap.wrap(b.x + b.vx * dt, GameConstants.WORLD_WIDTH);
            b.y = WorldWrap.wrap(b.y + b.vy * dt, GameConstants.WORLD_HEIGHT);
        }
    }

    // ------------------------------------------------------------------ collisions

    private void collideBulletsWithAsteroids() {
        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            for (int j = 0; j < asteroids.size(); j++) {
                Asteroid a = asteroids.get(j);
                if (CollisionDetector.circlesOverlap(b.x, b.y, GameConstants.BULLET_RADIUS,
                        a.x, a.y, hitRadius(a))) {
                    bullets.remove(i);
                    explode(a, shipById(b.ownerId()));
                    break; // la liste des rochers a changé : on passe à la balle suivante
                }
            }
        }
    }

    /** Un tir qui touche un autre vaisseau (non invulnérable) le détruit et rapporte des points au tireur. */
    private void collideBulletsWithShips() {
        if (!pvp) {
            return;
        }
        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            for (Ship s : ships) {
                if (!s.alive || s.id() == b.ownerId() || s.invulnerable > 0) {
                    continue;
                }
                if (CollisionDetector.circlesOverlap(b.x, b.y, GameConstants.BULLET_RADIUS,
                        s.x, s.y, GameConstants.SHIP_RADIUS * 0.9)) {
                    bullets.remove(i);
                    Ship killer = shipById(b.ownerId());
                    if (killer != null) {
                        killer.score += GameConstants.PVP_KILL_SCORE;
                    }
                    destroyShip(s);
                    break;
                }
            }
        }
    }

    private void collideShipsWithAsteroids() {
        for (Ship s : ships) {
            if (!s.alive) {
                continue;
            }
            for (int j = 0; j < asteroids.size(); j++) {
                Asteroid a = asteroids.get(j);
                if (CollisionDetector.circlesOverlap(s.x, s.y, GameConstants.SHIP_RADIUS * 0.85,
                        a.x, a.y, hitRadius(a))) {
                    explode(a, null); // le rocher éclate dans tous les cas
                    if (s.invulnerable <= 0) {
                        destroyShip(s);
                    }
                    break;
                }
            }
        }
    }

    /** Rayon de collision : un peu inférieur au rayon nominal car le contour est irrégulier. */
    private static double hitRadius(Asteroid a) {
        return a.radius() * 0.88;
    }

    private void explode(Asteroid a, Ship scorer) {
        asteroids.remove(a);
        asteroids.addAll(factory.fragments(a));
        if (scorer != null) {
            scorer.score += GameConstants.ASTEROID_SCORE[a.size() - 1];
        }
        fire(l -> l.onAsteroidExploded(a, scorer));
    }

    private void destroyShip(Ship s) {
        s.lives--;
        s.alive = false;
        s.thrusting = false;
        s.vx = 0;
        s.vy = 0;
        s.respawnTimer = s.lives > 0 ? GameConstants.RESPAWN_DELAY : -1;
        fire(l -> l.onShipDestroyed(s));
    }

    private void respawn(Ship s) {
        double[] p = safePoint(s, SPAWN_CLEARANCE);
        s.x = p[0];
        s.y = p[1];
        s.angle = -Math.PI / 2;
        s.vx = 0;
        s.vy = 0;
        s.alive = true;
        s.invulnerable = GameConstants.INVULNERABLE_TIME;
        fire(l -> l.onShipRespawned(s));
    }

    // ------------------------------------------------------------------ apparition de rochers

    private void spawnAsteroids(double dt) {
        spawnTimer -= dt;
        if (spawnTimer > 0 || asteroids.size() >= GameConstants.ASTEROID_TARGET_COUNT) {
            return;
        }
        for (int attempt = 0; attempt < 10; attempt++) {
            double x = rnd.nextBoolean() ? 0 : GameConstants.WORLD_WIDTH - 1;
            double y = rnd.nextDouble() * GameConstants.WORLD_HEIGHT;
            if (clearanceAt(x, y, null) >= SPAWN_CLEARANCE) {
                asteroids.add(factory.driftingAsteroid(factory.randomSize(), x, y));
                spawnTimer = GameConstants.ASTEROID_SPAWN_INTERVAL;
                return;
            }
        }
    }

    // ------------------------------------------------------------------ utilitaires

    /** Distance libre minimale (bord à bord) autour d'un point, hors le vaisseau {@code exclude}. */
    double clearanceAt(double x, double y, Ship exclude) {
        double min = Double.MAX_VALUE;
        for (Asteroid a : asteroids) {
            min = Math.min(min, CollisionDetector.torusDistance(x, y, a.x, a.y) - a.radius());
        }
        for (Ship s : ships) {
            if (s != exclude && s.alive) {
                min = Math.min(min, CollisionDetector.torusDistance(x, y, s.x, s.y) - GameConstants.SHIP_RADIUS);
            }
        }
        return min;
    }

    /** Point aléatoire dégagé d'au moins {@code clearance}, ou à défaut le meilleur trouvé après 40 essais. */
    double[] safePoint(Ship exclude, double clearance) {
        double[] best = {GameConstants.WORLD_WIDTH / 2, GameConstants.WORLD_HEIGHT / 2};
        double bestClearance = -Double.MAX_VALUE;
        for (int i = 0; i < 40; i++) {
            double x = rnd.nextDouble() * GameConstants.WORLD_WIDTH;
            double y = rnd.nextDouble() * GameConstants.WORLD_HEIGHT;
            double c = clearanceAt(x, y, exclude);
            if (c >= clearance) {
                return new double[] {x, y};
            }
            if (c > bestClearance) {
                bestClearance = c;
                best = new double[] {x, y};
            }
        }
        return best;
    }

    private Ship shipById(int id) {
        for (Ship s : ships) {
            if (s.id() == id) {
                return s;
            }
        }
        return null;
    }

    private void fire(java.util.function.Consumer<GameListener> event) {
        for (GameListener l : listeners) {
            event.accept(l);
        }
    }
}
