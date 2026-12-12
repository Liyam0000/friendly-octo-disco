# Changelog — Arnis GPS (Forge 1.20.1)

## 1.4.3
### Ajouté
- **Cache de tuiles permanent dans `arnis_cache/`** (dossier du jeu) : une tuile visitée est téléchargée une seule fois et gardée pour toujours. Nouvelle option `cacheDays` (0 = pour toujours, par défaut ; sinon nombre de jours avant expiration). Les zones déjà visitées fonctionnent hors ligne. Toujours aucun préchargement. L'ancien dossier `arnisgps_cache` est déplacé automatiquement vers `arnis_cache` (les tuiles déjà téléchargées sont conservées).
- **Plan IGN** (couche `GEOGRAPHICALGRIDSYSTEMS.PLANIGNV2` de la Géoplateforme) : plan « normal » gratuit, sans clé d'API ni inscription, avec repli automatique sur OpenStreetMap France. C'est le nouveau « Plan » du bouton Satellite | Plan et de la touche `B` (Satellite → Plan IGN → Plan CARTO → Plan sombre). Choix `PLAN_IGN` disponible dans `basemap`.
### Modifié
- Le nettoyage automatique du cache (14 jours) n'a plus lieu par défaut ; il ne s'applique que si `cacheDays` > 0.
- « Plan » CARTO Voyager s'appelle maintenant « Plan CARTO ».
- Tests ajoutés (`tools/GeoSelfTest.java`) : cycle des fonds de carte, URLs sans clé d'API.

## 1.4.2
### Corrigé
- **Position fausse (Saint-Étienne affiché comme Romans-sur-Isère)** : la carte embarquée par défaut n'était pas celle du monde (autre projection, autre zone), ce qui décalait la position d'environ 50 km. Elle est remplacée par votre `metadata.json` (projection `local`, lat 45.5265–46.3021, lon 4.2910–6.3019, x 0–155558, z 0–86245). Pas besoin de copier le fichier dans `config/arnisgps/` pour cette carte.
- **Guidage** : sur un itinéraire qui repasse au même endroit (aller-retour, boucle), les manoeuvres étaient placées sur le premier passage et les consignes s'affichaient dans le désordre. Elles sont maintenant placées dans l'ordre le long de la route (test ajouté dans `tools/GeoSelfTest.java`).
- **Itinéraire** : la config (mode, URL perso) est lue sur le thread client et non plus sur le thread réseau.
- **Mémoire** : une image de tuile n'est plus perdue si l'envoi vers le GPU échoue.
- **Démarrage** : `LOGGER` initialisé avant les singletons (`TileManager`, `RouteManager`, `GeoSearch`).
- **Recherche** : le texte tapé dans le champ de recherche n'est plus perdu quand la fenêtre est redimensionnée.
- **Libellés** : « À pied » et « Vélo » (accents).
### Divers
- Version 1.4.2 (`build.gradle`, `mods.toml`, README), tests de la carte embarquée ajoutés.
- À savoir : le centre de Saint-Étienne (45.44 N) est ~10 km au sud du bord de cette carte ; le bandeau « Hors de la zone Arnis » s'affiche donc là-bas, c'est normal.

## 1.4.1
- Message et bandeau rouge si aucun `metadata.json` n'est trouvé / si le joueur est hors de la zone.
- Cache de tuiles : taille automatique, plus de doubles téléchargements, nettoyage du cache disque (14 jours).
- Moins de travail par image (panneau FPS, textes de la grande carte, cadre de zone).
- Itinéraire : progression cherchée autour du segment connu (plus de saut sur un demi-tour).

## 1.4
- Panneau FPS / recommandations / heure, distance de rendu automatique, profil d'optimisation, GPS complet (recherche, guidage, modes pied/vélo/voiture).
