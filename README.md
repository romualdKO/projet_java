# NEON DRIFT — jeu de vaisseaux spatiaux 3D en réseau

Projet n°7 (Master 1). Java 21, Maven multi-modules, JavaFX 21 (rendu 3D `SubScene`), sockets TCP.

![menu](docs/capture-menu.png)
![solo](docs/capture-solo.png)

| Module | Rôle |
|---|---|
| `common` | modèles, physique pure, simulation `World`, protocole réseau (codec binaire), constantes |
| `server` | serveur autoritatif : lobby, simulation 60 Hz, snapshots 30 Hz, reconnexion |
| `client` | interface JavaFX : scène 3D, menus, HUD, prédiction et interpolation réseau |

## Prérequis
Java 21 uniquement : Maven est fourni par le wrapper (`mvnw`).

## Lancer
```
run-server.bat --min-players=2     (Windows)     ./run-server.sh --min-players=2
run-client.bat                                   ./run-client.sh
```
Au démarrage, le serveur affiche les adresses IP à donner aux autres joueurs.
Le premier lancement compile le projet (`--build` pour forcer une recompilation). Ensuite, **chaque client se lance
sans Maven** : on peut ouvrir autant de terminaux que de joueurs. Serveur : `--port=5555` (défaut) et
`--min-players=N` (défaut 1), `--bots=N --difficulty=facile|normal|difficile` (pilotes automatiques sur le serveur).
Dans le menu : *Solo contre l'ordinateur* (0 à 4 adversaires IA, 3 niveaux de difficulté, pseudo, couleur) ou *Multijoueur*
(pseudo, IP, port, couleur). En solo comme en ligne, les tirs touchent aussi les autres vaisseaux (+150 points).

Tests : `mvnw test` (64 tests, dont des tests d'intégration avec de vrais sockets).

## Commandes
| Action | Touches |
|---|---|
| Propulsion | Z / W / ↑ |
| Rotation | Q / A / ← et D / → |
| Tir | Espace |
| Téléportation | Shift / E (recharge 4 s, arrivée à un point dégagé) |
| Caméra : vue d'ensemble ↔ poursuite | C |
| Pause (reprendre / caméra / options / menu) | Échap (ou Start sur manette) |
| Manette | stick/croix : rotation · A ou gâchette : propulsion · X/RB : tir · B/LB : téléportation |

Les touches se reconfigurent dans *Options* (menu ou pause) et sont sauvegardées dans `~/.neondrift/keys.properties`.

## Architecture
- **Serveur autoritatif** : simule le monde à 60 Hz (`World`), diffuse un snapshot à 30 Hz et les événements
  (tir, explosion, téléportation…) de façon fiable. Les clients n'envoient que leurs entrées.
- **Client** : prédiction locale du vaisseau (même `PhysicsEngine` que le serveur) + réconciliation par numéro de
  séquence ; les autres entités sont interpolées environ 100 ms dans le passé.
- **Réseau** : TCP pour tout (`TCP_NODELAY`). Choix justifié : 2 à 8 joueurs en réseau local, les rares retards de
  retransmission sont masqués par l'interpolation, et on garde un protocole simple, ordonné et fiable.
- **Patterns** : State (`LobbyState`/`PlayingState` côté serveur), Observer (`GameListener` : effets côté client,
  diffusion côté serveur), Factory (`EntityFactory`), Strategy-like (`GameView` : solo, réseau, décor de menu).
- **Threads serveur** : les threads réseau ne font que déposer des messages dans une file ; un seul thread exécute
  la boucle de jeu, donc aucun verrou sur l'état.
- **Reconnexion** : un jeton est remis à chaque joueur ; après une coupure, il a 30 s pour revenir dans sa partie.
- **3D** : vaisseau chasseur, rochers, grille et planète (texture procédurale) construits en code, sans modèle externe ;
  caméra « vitrine » dans les menus. HUD en panneaux (score, vies, classement, téléportation, vitesse, radar).
- **IA** : `BotController` (esquive, visée prédictive, téléportation de secours) ; le même cerveau sert au solo
  (client) et aux pilotes automatiques du serveur.

## Avancement
- [x] Phase 1 : squelette, boucle de jeu, vaisseau
- [x] Phase 2 : rochers, tirs, collisions, éclatement, téléportation, vies, score
- [x] Phase 3 : serveur autoritatif, protocole, lobby, multijoueur, reconnexion
- [x] Rendu 3D (avancé depuis la phase 5 à votre demande)
- [ ] Phase 4 : sons et musique, options (volume, touches), manette, polish, UML, javadoc, guide de démo

## Déploiement
Voir [docs/DEPLOIEMENT.md](docs/DEPLOIEMENT.md) : page de présentation sur Vercel (`site/`), client sur GitHub Releases, serveur TCP via `Dockerfile` / `fly.toml`.
