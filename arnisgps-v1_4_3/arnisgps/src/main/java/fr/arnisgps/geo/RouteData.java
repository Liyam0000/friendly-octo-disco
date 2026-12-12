package fr.arnisgps.geo;

import java.util.ArrayList;
import java.util.List;

/** Itinéraire (polyligne lat/lon + manoeuvres) et calculs de progression. Pur Java, testable sans Minecraft. */
public final class RouteData {
    /** Une manoeuvre ("tournez à gauche"…). along = distance depuis le départ le long de la route (m). */
    public record Step(String type, String modifier, String name, double along) {
        /** Angle de la flèche en degrés horaires depuis le haut (0 = tout droit, 90 = droite, 180 = demi-tour). */
        public double angle() {
            if (modifier == null) return 0;
            return switch (modifier) {
                case "uturn" -> 180;
                case "sharp right" -> 135;
                case "right" -> 90;
                case "slight right" -> 45;
                case "slight left" -> -45;
                case "left" -> -90;
                case "sharp left" -> -135;
                default -> 0;
            };
        }

        /** Clé de traduction de l'instruction. */
        public String langKey() {
            if ("arrive".equals(type)) return "gui.arnisgps.turn.arrive";
            if (type != null && (type.contains("roundabout") || type.equals("rotary"))) return "gui.arnisgps.turn.roundabout";
            String m = modifier == null ? "straight" : modifier;
            return switch (m) {
                case "uturn" -> "gui.arnisgps.turn.uturn";
                case "sharp right" -> "gui.arnisgps.turn.sharp_right";
                case "right" -> "gui.arnisgps.turn.right";
                case "slight right" -> "gui.arnisgps.turn.slight_right";
                case "slight left" -> "gui.arnisgps.turn.slight_left";
                case "left" -> "gui.arnisgps.turn.left";
                case "sharp left" -> "gui.arnisgps.turn.sharp_left";
                default -> "gui.arnisgps.turn.straight";
            };
        }
    }

    public final double[] lat, lon;
    /** Distance cumulée (m) depuis le départ pour chaque point. */
    public final double[] cum;
    public final double total;
    /** Durée estimée par le service de routage (s), 0 si inconnue. */
    public final double duration;
    public final List<Step> steps = new ArrayList<>();

    // cache de projection Web Mercator (pixels monde) pour un zoom donné — thread de rendu uniquement
    public double[] wx, wy;
    public int projZoom = -1;

    public RouteData(double[] lat, double[] lon, double duration) {
        this.lat = lat;
        this.lon = lon;
        this.duration = duration;
        this.cum = new double[lat.length];
        for (int i = 1; i < lat.length; i++) {
            cum[i] = cum[i - 1] + GeoMath.haversine(lat[i - 1], lon[i - 1], lat[i], lon[i]);
        }
        this.total = lat.length > 0 ? cum[lat.length - 1] : 0;
    }

    public int size() { return lat.length; }

    /** Segment de la manoeuvre précédente : les manoeuvres se suivent dans l'ordre le long de la route. */
    private int stepHint = 0;

    /**
     * À appeler avant de publier la route (les manoeuvres sont placées sur la polyligne).
     * Chaque manoeuvre est cherchée À PARTIR de la précédente : avec une recherche complète, une route qui repasse
     * au même endroit (aller-retour, boucle) plaçait la manoeuvre sur le premier passage, et le guidage affichait
     * alors des consignes dans le désordre.
     */
    public void addStep(String type, String modifier, String name, double sLat, double sLon) {
        double[] pr = scanForward(sLat, sLon, Math.max(0, stepHint - 1));
        stepHint = (int) pr[2];
        steps.add(new Step(type, modifier, name == null ? "" : name, pr[1]));
    }

    /** Meilleur segment à partir de from ; à égalité (à ~0,5 m près) on garde le premier : le passage le plus proche. */
    private double[] scanForward(double pLat, double pLon, int from) {
        int last = lat.length - 1;
        if (last < 1) return new double[] {0, 0, 0};
        double kx = Math.cos(Math.toRadians(pLat)) * 111_320.0, ky = 110_574.0;
        double best = Double.MAX_VALUE, along = 0;
        int idx = Math.min(from, last - 1);
        for (int i = idx; i < last; i++) {
            double ax = (lon[i] - pLon) * kx, ay = (lat[i] - pLat) * ky;
            double bx = (lon[i + 1] - pLon) * kx, by = (lat[i + 1] - pLat) * ky;
            double dx = bx - ax, dy = by - ay, l2 = dx * dx + dy * dy;
            double t = l2 > 0 ? Math.max(0, Math.min(1, -(ax * dx + ay * dy) / l2)) : 0;
            double qx = ax + t * dx, qy = ay + t * dy, d2 = qx * qx + qy * qy;
            if (d2 + 0.25 < best) {
                best = d2;
                along = cum[i] + t * (cum[i + 1] - cum[i]);
                idx = i;
            }
        }
        return new double[] {Math.sqrt(best), along, idx};
    }

    /** Prochaine manoeuvre à plus de 4 m devant nous (le départ est ignoré), ou null. */
    public Step nextStep(double along) {
        for (Step s : steps) {
            if ("depart".equals(s.type())) continue;
            if (s.along() > along + 4) return s;
        }
        return null;
    }

    public void ensureProjected(int zoom) {
        if (projZoom == zoom) return;
        wx = new double[lat.length];
        wy = new double[lat.length];
        for (int i = 0; i < lat.length; i++) {
            wx[i] = Mercator.lonToPx(lon[i], zoom);
            wy[i] = Mercator.latToPx(lat[i], zoom);
        }
        projZoom = zoom;
    }

    /** Retourne {écart à la route (m), distance parcourue le long de la route (m), indice du segment} (recherche complète). */
    public double[] progress(double pLat, double pLon) {
        return progress(pLat, pLon, -1);
    }

    /**
     * Comme {@link #progress(double, double)}, mais cherche d'abord autour du segment connu à la mise à jour précédente
     * (hint). Deux gains : beaucoup moins de calcul sur les longs itinéraires, et surtout plus de saut en arrière quand
     * la route repasse au même endroit (demi-tour, aller-retour) : la recherche complète choisissait le premier passage.
     * Si le joueur est à plus de 40 m de cette zone, on retombe sur la recherche complète.
     */
    public double[] progress(double pLat, double pLon, int hint) {
        int last = lat.length - 1;
        if (hint >= 0 && last > 64) {
            double[] r = scan(pLat, pLon, Math.max(0, hint - 8), Math.min(last, hint + 300));
            if (r[0] <= 40.0) return r;
        }
        return scan(pLat, pLon, 0, last);
    }

    /** Meilleur segment parmi i = from .. to-1 (segment i -> i+1). */
    private double[] scan(double pLat, double pLon, int from, int to) {
        double kx = Math.cos(Math.toRadians(pLat)) * 111_320.0, ky = 110_574.0;
        double best = Double.MAX_VALUE, along = 0;
        int idx = from;
        for (int i = from; i < to; i++) {
            double ax = (lon[i] - pLon) * kx, ay = (lat[i] - pLat) * ky;
            double bx = (lon[i + 1] - pLon) * kx, by = (lat[i + 1] - pLat) * ky;
            double dx = bx - ax, dy = by - ay, l2 = dx * dx + dy * dy;
            double t = l2 > 0 ? Math.max(0, Math.min(1, -(ax * dx + ay * dy) / l2)) : 0;
            double qx = ax + t * dx, qy = ay + t * dy, d2 = qx * qx + qy * qy;
            if (d2 < best) {
                best = d2;
                along = cum[i] + t * (cum[i + 1] - cum[i]);
                idx = i;
            }
        }
        return new double[] {Math.sqrt(best), along, idx};
    }
}
