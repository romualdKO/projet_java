# Déploiement en 3 étapes
1. **Publier le jeu** : `git tag v1.0 && git push origin v1.0` — GitHub Actions construit `NeonDrift-windows.zip` (Java inclus) et crée la release.
2. **Page web** : sur vercel.com, *Add New → Project*, importer le dépôt, *Deploy* (rien à configurer, voir `vercel.json`).
3. **Jouer à plusieurs** : un joueur lance `NeonDriftServeur.exe` et communique l'adresse IP affichée ; les autres la saisissent dans Multijoueur.

Construction locale du paquet : `bash scripts/package.sh`.

## Serveur sur Internet (facultatif)
| Pièce | Où | Comment |
|---|---|---|
| Page de présentation + lien de téléchargement | **Vercel** | `vercel` à la racine (sert `site/`, voir `vercel.json`) |
| Client (JavaFX) | **GitHub Releases** | zip du dossier du projet ou installateur `jpackage` |
| Serveur multijoueur (TCP 5555) | **Fly.io** (TCP brut) ou n'importe quelle VM/VPS | `fly launch --no-deploy` puis `fly deploy` ; ou `docker build -t neon-drift . && docker run -p 5555:5555 neon-drift` |

Après déploiement du serveur, les joueurs saisissent dans Multijoueur : l'adresse `neon-drift-server.fly.dev` (ou l'IP de la VM) et le port 5555.
Vercel, Render (service web) et Netlify ne relaient pas le TCP brut : ne pas y mettre le serveur.
