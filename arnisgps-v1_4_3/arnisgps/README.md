# Arnis GPS — Forge 1.20.1 (client-side)

Mini-carte GPS + grande carte (satellite ou plan) avec votre position en temps réel, calée sur une map générée par Arnis.

## Compiler (une seule commande, tout est téléchargé automatiquement)
Prérequis : **JDK 17** (Forge 1.20.1 / Gradle 8.1.1 ne tournent pas sous Java 21).

    Windows :  gradlew.bat build
    Linux/Mac: ./gradlew build

Le jar est dans `build/libs/arnisgps-forge-1.20.1-1.4.3.jar` → à copier dans `.minecraft/mods/` (Forge 1.20.1, 47.x).

Sans rien installer : poussez ce dossier sur un dépôt GitHub, l'onglet *Actions* → "Build mod" produit le jar en artefact.

## Utilisation
- `M` : grande carte (glisser = déplacer, molette = zoom, clic droit = copier lat/lon, **Maj + clic droit = définir une destination**, `C`/Espace = recentrer)
- `N` : afficher/masquer la mini-carte (bas à droite)
- `B` : fond de carte **Satellite → Plan → Plan sombre** (sur la grande carte : bouton Satellite | Plan en bas à droite)
- `V` : mini-carte qui tourne avec vous (comme un GPS) ou nord toujours en haut
- Pavé numérique `+` / `-` : zoom de la mini-carte
- metadata.json : lu dans le dossier du monde solo, sinon `config/arnisgps/metadata.json`, sinon la version embarquée (celle fournie : lat 45.526–46.302, lon 4.291–6.302, projection `local`). Pour un autre monde, copiez son `metadata.json` dans `config/arnisgps/`.
- Config : `config/arnisgps-client.toml` (style, taille, zoom, rotation, retina, URL de tuiles perso, décalage X/Z, cache).

## Mini-carte GPS
- Cadre arrondi sombre avec ombre, point bleu + cône de direction, halo pulsant, "N" posé sur le cadre.
- Pastille de coordonnées ; avec une destination : pointillés + épingle (ou flèche sur le bord si hors champ) et distance. La destination s'efface toute seule à moins de 6 m.
- Chargement léger : aucune tuile préchargée, 1 thread, file prioritaire (centre d'abord), décodage hors du thread de rendu, cache disque permanent, tuile parente agrandie en attendant la vraie, puis fondu.
- Pastilles : fond de carte (SATELLITE/PLAN), coordonnées, vitesse (km/h), distance + heure d'arrivée estimée à *votre* vitesse.

## Itinéraire sur les rues
Maj + clic droit sur la grande carte : l'itinéraire est calculé (service OSRM public de FOSSGIS, basé sur OpenStreetMap, **connexion internet requise**) et tracé en bleu sur la mini-carte et la grande carte. La pastille affiche la distance restante le long de la route ; si vous vous écartez de plus de 45 m, il est recalculé. En cas d'échec du service : repli sur la ligne droite. Mode (`FOOT`/`BIKE`/`CAR`) ou URL OSRM perso dans la config (`routeMode`, `customRouteUrl`). Le serveur public est gratuit mais sans garantie : usage raisonnable.

## GPS complet
- **Recherche** : champ en haut de la grande carte (`M`) : tapez un lieu/une adresse + Entrée (Nominatim/OSM, limité à la zone de la carte) → destination + itinéraire.
- **Guidage** : carte « prochaine manoeuvre » (flèche, distance, consigne, nom de rue) au-dessus de la mini-carte, distance restante + durée estimée, tracé qui se « consomme » au fil du trajet.
- `G` : mode d'itinéraire à pied / vélo / voiture (recalcul immédiat).

## Performances et FPS (v1.4)
Panneau en haut à droite (`P`) : FPS, FPS « bas », distance de rendu/simulation, **heure** (Paris par défaut, `H` pour changer de fuseau) et **recommandations** qui s'adaptent à vos mesures. `K` : distance de rendu automatique (vise `targetFps`, 30 par défaut, entre `minRenderDistance` et `maxRenderDistance`). `J` : profil d'optimisation en une touche. Détails, réglages Embeddium / Distant Horizons / Java et conseils pour votre pack : voir **OPTIMISATION.md**.

## Nouveautés (v1.4.3)
- **Cache permanent `arnis_cache/`** (dans le dossier du jeu, `.minecraft/arnis_cache`) : chaque tuile visitée est téléchargée une seule fois puis gardée pour toujours (`cacheDays = 0` dans la config ; mettez un nombre de jours pour qu'elles expirent). Les zones déjà visitées s'affichent même sans internet. Aucun préchargement : seulement ce que vous regardez. L'ancien dossier `arnisgps_cache` est déplacé automatiquement.
- **Nouveau plan « normal » : Plan IGN** (Géoplateforme, gratuit, **sans clé ni inscription**), avec repli automatique sur OpenStreetMap France. C'est maintenant le « Plan » du bouton Satellite | Plan et de la touche `B` (Satellite → Plan IGN → Plan CARTO → Plan sombre). OSM, CARTO Voyager/Light restent dans la config (`basemap`).

## Correctifs (v1.4.2)
Voir **CHANGELOG.md**. Principal : la carte embarquée par défaut est maintenant celle de votre monde (projection `local`, Lyon / Alpes du Nord) ; avant, elle décalait la position de ~50 km (Saint-Étienne affiché comme Romans-sur-Isère).

## Correctifs et optimisations (v1.4.1)
- **Position incohérente ?** Si aucun `metadata.json` n'est trouvé (dossier du monde ou `config/arnisgps/`), le mod utilise la carte embarquée et le dit une fois dans le chat et dans `latest.log` ; si vous êtes hors de la zone de la carte, la mini-carte affiche un bandeau rouge « Hors de la zone Arnis ».
- **Cache de tuiles** : avant, sur un grand écran ou à petit zoom, les tuiles visibles pouvaient dépasser `maxTiles` et être supprimées puis rechargées à chaque image ; le cache s'agrandit maintenant tout seul. Plus de doubles téléchargements, les demandes de l'ancien fond de carte sont abandonnées au changement de style, et le cache disque (`arnisgps_cache/`) est enfin nettoyé au lancement (tuiles de plus de 14 jours).
- **Moins de travail par image** : panneau FPS (textes, fuseau horaire, découpage des conseils) recalculé 2 fois par seconde au lieu de chaque image ; textes de la grande carte à 10 Hz ; cadre de la zone Arnis tracé seulement s'il est visible ; plus d'allocation dans le calcul des « FPS bas ».
- **Itinéraire** : la progression est cherchée autour du segment connu (moins de calcul, et plus de saut en arrière sur un aller-retour ou un demi-tour).

## Performances (PC modeste)
Le préchargement a été **supprimé** : seules les tuiles visibles sont chargées, une par une. Réglages dans `config/arnisgps-client.toml` :

- `tileThreads` (1 par défaut) : threads de chargement ; montez à 2-3 si votre processeur a de la marge ;
- `uploadsPerFrame` (2) : tuiles envoyées au GPU par image ;
- `maxTiles` (64) : tuiles gardées en mémoire graphique ;
- `retinaTiles` (false) : à laisser désactivé sur un PC sans carte graphique dédiée.

## Fonds de carte
Par défaut **Satellite** : photos aériennes de l'IGN (Géoplateforme, France, gratuit, sans clé), avec repli automatique sur Esri World Imagery. `Plan` = Plan IGN (gratuit, sans clé, repli OSM France), `Plan CARTO` = CARTO Voyager, `Plan sombre` = CARTO Dark Matter (données © OpenStreetMap contributors, style © CARTO) ; `LIGHT` et `OSM` restent disponibles via `basemap` dans la config. Les attributions sont affichées : à conserver. Pour une diffusion large, prenez un fournisseur dédié et renseignez `customTileUrl`.

## Conversion
`projection = web_mercator` (maps actuelles) : les bornes GPS sont les bords extérieurs des blocs.

    Y(lat) = ln(tan(45° + lat/2))
    lon = minGeoLon + (x - minMcX) / (maxMcX + 1 - minMcX) * (maxGeoLon - minGeoLon)
    Y   = Y(maxGeoLat) - (z - minMcZ) / (maxMcZ + 1 - minMcZ) * (Y(maxGeoLat) - Y(minGeoLat))

`projection = local` (anciennes maps) : interpolation linéaire sur `[minMc, maxMc]`. Dans les deux cas z croît vers le sud.

Après une nouvelle génération, inutile de recompiler : copiez le nouveau `metadata.json` dans `config/arnisgps/`.

Test autonome (sans Minecraft) :

    javac -d out src/main/java/fr/arnisgps/geo/*.java src/main/java/fr/arnisgps/client/MapStyle.java tools/GeoSelfTest.java && java -cp out GeoSelfTest
