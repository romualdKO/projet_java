package com.esatic.neondrift.common.ai;

import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.model.Asteroid;
import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.model.Ship;
import com.esatic.neondrift.common.physics.WorldWrap;
import com.esatic.neondrift.common.sim.World;
import java.util.Random;

/**
 * Pilote automatique. Il produit un {@link InputState} à chaque tick, exactement comme un joueur humain :
 * il n'a donc aucun pouvoir spécial et passe par la même physique, les mêmes cooldowns et les mêmes collisions.
 *
 * <p>Priorités : 1) esquiver (virage de côté, puis téléportation en dernier recours) ; 2) viser la cible la plus
 * intéressante avec anticipation du déplacement ; 3) rester à vitesse maîtrisée. Les erreurs de visée aléatoires
 * et la probabilité de tir dépendent de la {@link Difficulty}.
 */
public final class BotController {

    private static final double MAX_FIRE_RANGE = 820;
    private static final double TURN_DEADZONE = 0.04;
    private static final double TWO_PI = 2 * Math.PI;

    private final Difficulty difficulty;
    private final Random rnd;
    private double aimError;
    private double aimErrorTimer;
    private int targetShipId = -1;
    private int targetAsteroidId = -1;

    public BotController(Difficulty difficulty, long seed) {
        this.difficulty = difficulty;
        this.rnd = new Random(seed);
    }

    /** Décide des entrées de {@code self} pour ce tick. */
    public InputState decide(World world, Ship self, double dt) {
        if (!self.alive) {
            return InputState.NONE;
        }
        aimErrorTimer -= dt;
        if (aimErrorTimer <= 0) {
            aimError = (rnd.nextDouble() * 2 - 1) * difficulty.aimNoise();
            aimErrorTimer = 0.35 + rnd.nextDouble() * 0.3;
        }

        // ---- 1. danger
        Asteroid threat = null;
        double threatTime = Double.MAX_VALUE;
        double threatDist = Double.MAX_VALUE;
        for (Asteroid a : world.asteroids()) {
            double dx = WorldWrap.shortestDelta(self.x, a.x, GameConstants.WORLD_WIDTH);
            double dy = WorldWrap.shortestDelta(self.y, a.y, GameConstants.WORLD_HEIGHT);
            double rvx = a.vx - self.vx;
            double rvy = a.vy - self.vy;
            double limit = a.radius() * 0.88 + GameConstants.SHIP_RADIUS + 28;
            double dist = Math.hypot(dx, dy);
            double vv = rvx * rvx + rvy * rvy;
            double t = vv < 1e-6 ? Double.MAX_VALUE : -(dx * rvx + dy * rvy) / vv; // instant de plus grande proximité
            double miss;
            if (dist < limit + 40) {
                // déjà tout près : danger si le rocher se rapproche (ou s'il est déjà dans la zone de collision)
                boolean approaching = dx * rvx + dy * rvy < 0;
                if (!approaching && dist >= limit) {
                    continue;
                }
                t = 0;
                miss = 0;
            } else if (t < 0 || t > difficulty.dodgeHorizon()) {
                continue;
            } else {
                miss = Math.hypot(dx + rvx * t, dy + rvy * t);
            }
            if (miss < limit && t < threatTime) {
                threat = a;
                threatTime = t;
                threatDist = dist;
            }
        }

        boolean thrust = false;
        boolean fire = false;
        boolean teleport = false;
        double desired;

        if (threat != null) {
            // ---- esquive : on s'éloigne en biais, côté choisi selon la géométrie de la trajectoire
            double dx = WorldWrap.shortestDelta(self.x, threat.x, GameConstants.WORLD_WIDTH);
            double dy = WorldWrap.shortestDelta(self.y, threat.y, GameConstants.WORLD_HEIGHT);
            double away = Math.atan2(-dy, -dx);
            double cross = dx * (threat.vy - self.vy) - dy * (threat.vx - self.vx);
            desired = away + (cross > 0 ? 0.9 : -0.9);
            double diff = WorldWrap.shortestDelta(self.angle, desired, TWO_PI);
            thrust = Math.abs(diff) < 1.0;
            teleport = threatTime < 0.30 && threatDist < threat.radius() + GameConstants.SHIP_RADIUS + 70
                    && self.teleportCooldown <= 0;
        } else {
            // ---- attaque
            double[] aim = chooseTarget(world, self);
            if (aim != null) {
                desired = aim[0] + aimError;
                double dist = aim[1];
                double diff = WorldWrap.shortestDelta(self.angle, desired, TWO_PI);
                if (dist < MAX_FIRE_RANGE && Math.abs(diff) < difficulty.fireTolerance()
                        && rnd.nextDouble() < difficulty.fireChance()) {
                    fire = true;
                }
                // se rapprocher tant que la cible est loin et que la vitesse reste raisonnable
                thrust = dist > 420 && Math.abs(diff) < 0.6 && self.speed() < difficulty.cruiseSpeed();
            } else {
                desired = self.angle;
            }
            // freinage : trop vite -> on se retourne contre sa vitesse et on pousse
            if (self.speed() > difficulty.cruiseSpeed() * 1.4) {
                desired = Math.atan2(self.vy, self.vx) + Math.PI;
                double diff = WorldWrap.shortestDelta(self.angle, desired, TWO_PI);
                thrust = Math.abs(diff) < 0.5;
                fire = false;
            }
        }

        double diff = WorldWrap.shortestDelta(self.angle, desired, TWO_PI);
        boolean left = diff < -TURN_DEADZONE;
        boolean right = diff > TURN_DEADZONE;
        return new InputState(thrust, left, right, fire, teleport);
    }

    /**
     * Choisit la meilleure cible et renvoie {angle de tir avec anticipation, distance}, ou {@code null}.
     * Une cible déjà choisie est conservée tant qu'elle reste presque aussi proche que la meilleure (stabilité).
     */
    private double[] chooseTarget(World world, Ship self) {
        double bestScore = Double.MAX_VALUE;
        double keptScore = Double.MAX_VALUE;
        double[] best = null;
        double[] kept = null;
        int bestShip = -1;
        int bestAst = -1;

        for (Asteroid a : world.asteroids()) {
            double[] r = lead(self, a.x, a.y, a.vx, a.vy);
            if (r[1] > 1000) {
                continue;
            }
            double score = r[1] - (a.size() == 1 ? 80 : 0); // les petits rapportent le plus
            if (score < bestScore) {
                bestScore = score;
                best = r;
                bestShip = -1;
                bestAst = a.id();
            }
            if (a.id() == targetAsteroidId) {
                keptScore = score;
                kept = r;
            }
        }
        for (Ship s : world.ships()) {
            if (s == self || !s.alive || s.invulnerable > 0) {
                continue;
            }
            double[] r = lead(self, s.x, s.y, s.vx, s.vy);
            if (r[1] > 1000) {
                continue;
            }
            double score = r[1] * (1.0 - 0.6 * difficulty.aggression());
            if (score < bestScore) {
                bestScore = score;
                best = r;
                bestShip = s.id();
                bestAst = -1;
            }
            if (s.id() == targetShipId) {
                keptScore = score;
                kept = r;
            }
        }
        if (kept != null && keptScore < bestScore * 1.3) {
            return kept;
        }
        targetShipId = bestShip;
        targetAsteroidId = bestAst;
        return best;
    }

    /** Angle de tir pour toucher une cible mobile (deux itérations de calcul du temps de vol) et distance actuelle. */
    private static double[] lead(Ship self, double tx, double ty, double tvx, double tvy) {
        double dx = WorldWrap.shortestDelta(self.x, tx, GameConstants.WORLD_WIDTH);
        double dy = WorldWrap.shortestDelta(self.y, ty, GameConstants.WORLD_HEIGHT);
        double dist = Math.hypot(dx, dy);
        double t = dist / GameConstants.BULLET_SPEED;
        double px = dx;
        double py = dy;
        for (int i = 0; i < 2; i++) {
            px = dx + (tvx - self.vx) * t;
            py = dy + (tvy - self.vy) * t;
            t = Math.hypot(px, py) / GameConstants.BULLET_SPEED;
        }
        return new double[] {Math.atan2(py, px), dist};
    }
}
