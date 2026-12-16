package com.esatic.neondrift.common.ai;

/** Niveau des pilotes automatiques : précision, agressivité, vitesse de croisière et anticipation des dangers. */
public enum Difficulty {

    EASY("Facile", 0.30, 0.17, 150, 1.1, 0.15, 0.35),
    NORMAL("Normal", 0.14, 0.10, 220, 1.6, 0.45, 0.60),
    HARD("Difficile", 0.05, 0.06, 300, 2.2, 0.80, 0.90);

    private final String label;
    private final double aimNoise;
    private final double fireTolerance;
    private final double cruiseSpeed;
    private final double dodgeHorizon;
    private final double aggression;
    private final double fireChance;

    Difficulty(String label, double aimNoise, double fireTolerance, double cruiseSpeed, double dodgeHorizon,
               double aggression, double fireChance) {
        this.label = label;
        this.aimNoise = aimNoise;
        this.fireTolerance = fireTolerance;
        this.cruiseSpeed = cruiseSpeed;
        this.dodgeHorizon = dodgeHorizon;
        this.aggression = aggression;
        this.fireChance = fireChance;
    }

    public String label() {
        return label;
    }

    /** Erreur de visée maximale (radians), renouvelée régulièrement. */
    double aimNoise() {
        return aimNoise;
    }

    /** Écart angulaire maximal pour déclencher un tir (radians). */
    double fireTolerance() {
        return fireTolerance;
    }

    /** Vitesse à ne pas dépasser en temps normal (px/s). */
    double cruiseSpeed() {
        return cruiseSpeed;
    }

    /** Anticipation des collisions (secondes). */
    double dodgeHorizon() {
        return dodgeHorizon;
    }

    /** Préférence pour viser les vaisseaux adverses plutôt que les rochers (0 à 1). */
    double aggression() {
        return aggression;
    }

    /** Probabilité de tirer à chaque tick quand la visée est bonne. */
    double fireChance() {
        return fireChance;
    }

    /** Lecture tolérante d'un nom (« easy », « facile »…), {@code NORMAL} par défaut. */
    public static Difficulty parse(String s) {
        if (s == null) {
            return NORMAL;
        }
        String v = s.trim().toLowerCase();
        for (Difficulty d : values()) {
            if (d.name().toLowerCase().equals(v) || d.label.toLowerCase().equals(v)) {
                return d;
            }
        }
        return NORMAL;
    }
}
