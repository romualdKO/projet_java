# Guide de démonstration (soutenance, ~5 min)

1. **Lancement** : `run-server.bat --min-players=2` puis `run-client.bat` dans deux terminaux (ou deux machines).
2. **Menu** : vaisseau 3D en vitrine, planète, étoiles. Montrer *Jouer en solo* (rapide) puis *Multijoueur*.
3. **Solo** : propulsion/inertie (Z, Q, D), tir (Espace), éclatement des rochers en fragments, monde torique
   (sortir d'un bord), téléportation (Shift) avec cooldown visible dans le HUD, caméra C (poursuite).
4. **Pause** (Échap) : volumes musique et bruitages.
5. **Multijoueur** : deux joueurs, pseudos/couleurs différents, lobby « prêt », compte à rebours, scores en direct,
   tir entre joueurs (+150), vies et réapparition invulnérable, écran de fin avec classement et « Rejouer ».
6. **Déconnexion/reconnexion** : fermer un client en partie → il a 30 s pour revenir (relancer et se reconnecter).
7. **Architecture** (docs/UML.md) : serveur autoritatif 60 Hz, snapshots 30 Hz, prédiction + interpolation client,
   patterns State / Observer / Factory, TCP justifié (réseau local, fiabilité, simplicité).
8. **Tests** : `mvnw test` (64 tests, dont intégration avec vrais sockets).
