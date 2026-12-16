package com.esatic.neondrift.client.game;

import java.util.List;

/** Un épisode de l'histoire : récit, objectif et difficulté du champ de rochers. */
public record Episode(String title, String briefing, String success, Goal goal, int target, int rocks) {

    /** Type d'objectif : atteindre un score, ou survivre un certain nombre de secondes. */
    public enum Goal { SCORE, SURVIVE }

    /** Texte court de l'objectif, affiché dans le HUD. */
    public String objectiveText() {
        return goal == Goal.SCORE ? "Atteindre " + target + " points" : "Survivre " + target + " secondes";
    }

    /** Campagne : « Les Veilleurs d'Orion », cinq épisodes. */
    public static final List<Episode> CAMPAIGN = List.of(
            new Episode("Le réveil",
                    "An 2387. Vous vous éveillez à bord du chasseur « Aube », seul survivant de la station Orion. "
                            + "Les systèmes sont rouges, le carburant d'urgence tient. Entre vous et la balise de secours : "
                            + "un champ de débris. Apprenez à piloter. Brisez les rochers qui vous barrent la route.",
                    "La balise répond. Un signal faible, quelque part dans la ceinture de Kepler : "
                            + "d'autres vaisseaux ont survécu.",
                    Goal.SCORE, 500, 8),
            new Episode("La ceinture de Kepler",
                    "La ceinture est dense et instable : les rochers dérivent de partout. "
                            + "Pas question de tout détruire. Tenez le temps nécessaire pour que les capteurs "
                            + "triangulent le signal. Utilisez la téléportation pour vous sortir des impasses.",
                    "Triangulation terminée. Le signal vient de plus loin : une épave en orbite autour de Nyx, "
                            + "une planète que nul n'a cartographiée.",
                    Goal.SURVIVE, 45, 12),
            new Episode("Signal fantôme",
                    "L'épave est vide, mais son journal parle de « veilleurs » : des sentinelles qui brisent "
                            + "tout ce qui approche de Nyx. Les rochers ne sont pas naturels. "
                            + "Détruisez-les pour récupérer les données de l'épave.",
                    "Les données sont téléchargées : les rochers sont les restes d'une arme ancienne, "
                            + "réveillée par votre arrivée. Elle se tourne vers vous.",
                    Goal.SCORE, 1500, 10),
            new Episode("Tempête de météores",
                    "L'arme libère une tempête. Les rochers accélèrent, plus nombreux, plus serrés. "
                            + "Votre seule chance : tenir jusqu'à ce que son énergie s'épuise. "
                            + "Restez en mouvement. Ne cherchez pas la gloire, cherchez la sortie.",
                    "La tempête faiblit. Au centre, une lueur : le cœur de Nyx, la source de l'arme. "
                            + "Plus que lui.",
                    Goal.SURVIVE, 60, 14),
            new Episode("Le cœur de Nyx",
                    "Dernier assaut. Le cœur de Nyx projette tout ce qu'il peut. "
                            + "Détruisez assez de débris pour saturer ses circuits et couper l'arme à jamais. "
                            + "Pour Orion.",
                    "Le cœur s'éteint. Les rochers retombent dans le silence. Orion est vengée, "
                            + "et la route du retour est ouverte. Bien joué, pilote.",
                    Goal.SCORE, 3000, 12));
}
