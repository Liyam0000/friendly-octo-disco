package fr.arnisgps.client;

import net.minecraftforge.common.ForgeConfigSpec;

public final class GpsConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.EnumValue<MapStyle> MAP_STYLE;
    public static final ForgeConfigSpec.ConfigValue<String> CUSTOM_TILE_URL;
    public static final ForgeConfigSpec.EnumValue<RouteMode> ROUTE_MODE;
    public static final ForgeConfigSpec.ConfigValue<String> CUSTOM_ROUTE_URL;
    public static final ForgeConfigSpec.BooleanValue RETINA;
    public static final ForgeConfigSpec.BooleanValue HUD_ENABLED;
    public static final ForgeConfigSpec.BooleanValue HUD_ROTATE;
    public static final ForgeConfigSpec.IntValue HUD_SIZE;
    public static final ForgeConfigSpec.IntValue HUD_ZOOM;
    public static final ForgeConfigSpec.IntValue MAX_TILES;
    public static final ForgeConfigSpec.IntValue TILE_THREADS;
    public static final ForgeConfigSpec.IntValue UPLOADS_PER_FRAME;
    public static final ForgeConfigSpec.IntValue CACHE_DAYS;
    public static final ForgeConfigSpec.BooleanValue PERF_HUD;
    public static final ForgeConfigSpec.IntValue PERF_HUD_Y;
    public static final ForgeConfigSpec.BooleanValue SHOW_TIME;
    public static final ForgeConfigSpec.ConfigValue<String> TIME_ZONE;
    public static final ForgeConfigSpec.BooleanValue AUTO_RENDER_DISTANCE;
    public static final ForgeConfigSpec.IntValue TARGET_FPS;
    public static final ForgeConfigSpec.IntValue MIN_RENDER_DISTANCE;
    public static final ForgeConfigSpec.IntValue MAX_RENDER_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue OFFSET_X;
    public static final ForgeConfigSpec.DoubleValue OFFSET_Z;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MAP_STYLE = b.comment("Fond de carte : SATELLITE (photos aériennes IGN), PLAN_IGN (plan IGN gratuit sans clé), VOYAGER (plan CARTO), DARK (plan sombre), LIGHT, OSM. Touche B ou bouton de la grande carte pour changer en jeu.")
                .defineEnum("basemap", MapStyle.SATELLITE);
        CUSTOM_TILE_URL = b.comment("URL de tuiles personnalisée ({z}/{x}/{y}, optionnel {r} et {s}). Vide = utiliser basemap. Respectez la politique d'usage du serveur choisi.")
                .define("customTileUrl", "");
        ROUTE_MODE = b.comment("Type d'itinéraire : FOOT (à pied), BIKE (vélo), CAR (voiture). Service OSRM public de FOSSGIS : connexion internet requise.")
                .defineEnum("routeMode", RouteMode.FOOT);
        CUSTOM_ROUTE_URL = b.comment("URL OSRM personnalisée avec {lon1},{lat1};{lon2},{lat2} et ?overview=full&geometries=geojson. Vide = utiliser routeMode.")
                .define("customRouteUrl", "");
        RETINA = b.comment("Tuiles haute définition (@2x) quand le style les supporte : plus net, mais 4x plus de mémoire GPU et de téléchargement.")
                .define("retinaTiles", false);
        HUD_ENABLED = b.comment("Afficher la mini-carte au démarrage (touche N pour basculer)")
                .define("hudEnabled", true);
        HUD_ROTATE = b.comment("Mini-carte qui tourne avec le joueur (le haut = là où vous regardez), comme un GPS. Touche V pour basculer.")
                .define("hudRotate", true);
        HUD_SIZE = b.comment("Taille de la mini-carte (pixels GUI)").defineInRange("hudSize", 140, 80, 256);
        HUD_ZOOM = b.comment("Zoom de la mini-carte (17 ~ quartier, 19 ~ rue). Pavé num. +/- en jeu.")
                .defineInRange("hudZoom", 17, 12, 19);
        MAX_TILES = b.comment("Nombre min de tuiles gardées en mémoire GPU (256x256x4 octets chacune, x4 en retina). Le mod l'augmente tout seul si l'écran affiche plus de tuiles que cette valeur.")
                .defineInRange("maxTiles", 64, 24, 1024);
        TILE_THREADS = b.comment("Threads de chargement des tuiles. 1 = le plus léger (PC modeste) ; 2-3 = plus rapide si votre processeur a de la marge.")
                .defineInRange("tileThreads", 1, 1, 4);
        UPLOADS_PER_FRAME = b.comment("Nombre max de tuiles envoyées au GPU par image. Bas = pas de saccade (PC modeste).")
                .defineInRange("uploadsPerFrame", 2, 1, 8);
        CACHE_DAYS = b.comment("Cache de tuiles (dossier arnis_cache/ du jeu) : chaque tuile visitée est téléchargée UNE fois puis gardée sur le disque. 0 = on la garde pour toujours (valeur conseillée : les zones déjà visitées marchent même sans internet) ; sinon nombre de jours avant suppression/retéléchargement.")
                .defineInRange("cacheDays", 0, 0, 3650);
        b.push("performance");
        PERF_HUD = b.comment("Afficher FPS + recommandations + heure en haut à droite (touche P pour basculer)")
                .define("perfHud", true);
        PERF_HUD_Y = b.comment("Position verticale du panneau (pixels GUI depuis le haut ; augmentez si les effets de potion le chevauchent)")
                .defineInRange("perfHudY", 6, 0, 300);
        SHOW_TIME = b.comment("Afficher l'heure réelle dans le panneau").define("showTime", true);
        TIME_ZONE = b.comment("Fuseau horaire de l'horloge (touche H pour parcourir une liste). N'importe quel identifiant Java valide : Europe/Paris, America/New_York, Asia/Tokyo, UTC...")
                .define("timeZone", "Europe/Paris");
        AUTO_RENDER_DISTANCE = b.comment("Distance de rendu automatique : baisse/monte la distance entre minRenderDistance et maxRenderDistance pour tenir targetFps (touche K pour basculer)")
                .define("autoRenderDistance", true);
        TARGET_FPS = b.comment("FPS visés par la distance de rendu automatique").defineInRange("targetFps", 30, 20, 120);
        MIN_RENDER_DISTANCE = b.comment("Distance de rendu minimale que l'automatisme peut atteindre (chunks)")
                .defineInRange("minRenderDistance", 4, 2, 32);
        MAX_RENDER_DISTANCE = b.comment("Distance de rendu maximale que l'automatisme peut atteindre (chunks). Mettez 32 si votre PC le supporte ; sur un petit processeur (2 coeurs) 8-12 est réaliste.")
                .defineInRange("maxRenderDistance", 12, 8, 32);
        b.pop();
        OFFSET_X = b.comment("Décalage X (blocs) si votre map Arnis a été déplacée").defineInRange("offsetX", 0.0, -1.0e7, 1.0e7);
        OFFSET_Z = b.comment("Décalage Z (blocs) si votre map Arnis a été déplacée").defineInRange("offsetZ", 0.0, -1.0e7, 1.0e7);
        SPEC = b.build();
    }

    private GpsConfig() {}
}
