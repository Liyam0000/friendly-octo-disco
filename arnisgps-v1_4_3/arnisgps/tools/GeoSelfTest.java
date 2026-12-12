import fr.arnisgps.geo.*;
import fr.arnisgps.client.MapStyle;
public class GeoSelfTest {
    static int fail = 0;
    static void check(String n, boolean ok) { System.out.println((ok ? "OK   " : "FAIL ") + n); if (!ok) fail++; }
    static boolean near(double a, double b, double e) { return Math.abs(a - b) <= e; }
    public static void main(String[] a) {
        // metadata.json fourni (web_mercator)
        double s0 = 45.21258879020804, n0 = 46.42566846234424, w0 = 3.80743829113638, e0 = 6.440295708863619;
        GeoMapper m = new GeoMapper(-102016, 102015, -67808, 67087, s0, n0, w0, e0, 0, 0, true);
        check("coin NO", near(m.lat(-67808), n0, 1e-10) && near(m.lon(-102016), w0, 1e-10));
        check("coin SE (bord exterieur du dernier bloc)", near(m.lat(67088), s0, 1e-10) && near(m.lon(102016), e0, 1e-10));
        // points calcules par le code Rust d'Arnis (src/projection/web_mercator.rs), origine 45.819195, 5.123867
        double[][] ref = {
                {0, 0, 45.819195000000, 5.123867000000},
                {-50000.5, -40000.25, 46.177763998802, 4.478653566249},
                {73456, 12345, 45.708063061009, 6.071753480927},
                {-101000, 66000, 45.222478596760, 3.820548897004},
                {99999, -66666, 46.415509700573, 6.414268059223},
                {1, -360, 45.822432463657, 5.123879904140}};
        double worst = 0, back = 0;
        for (double[] r : ref) {
            worst = Math.max(worst, GeoMath.haversine(m.lat(r[1]), m.lon(r[0]), r[2], r[3]));
            back = Math.max(back, Math.hypot(m.x(r[3]) - r[0], m.z(r[2]) - r[1]));
        }
        System.out.printf("ecart max avec Arnis : %.6f m, retour : %.6f bloc%n", worst, back);
        check("Minecraft -> GPS = Arnis (< 1 cm)", worst < 0.01);
        check("GPS -> Minecraft = Arnis (< 0.01 bloc)", back < 0.01);
        check("sud = z croissant, est = x croissant", m.lat(1000) < m.lat(0) && m.lon(1000) > m.lon(0));
        check("inBounds", m.inBounds(-102016, -67808) && m.inBounds(102015.9, 67087.9)
                && !m.inBounds(-102017, 0) && !m.inBounds(102016, 0) && !m.inBounds(0, 67088));
        GeoMapper auto = new GeoMapper(-102016, 102015, -67808, 67087, s0, n0, w0, e0, 0, 0);
        check("projection deduite : web_mercator", auto.webMercator && auto.lat(12345) == m.lat(12345));
        GeoMapper loc = new GeoMapper(0, 106104, 0, 66514, 45.65, 46.25, 4.76, 6.13, 0, 0);
        check("ancienne projection local inchangee", !loc.webMercator && near(loc.lat(33257), 45.95, 1e-12)
                && near(loc.lon(53052), 5.445, 1e-12) && near(loc.z(45.95), 33257, 1e-6));
        GeoMapper off = new GeoMapper(0, 100, 0, 100, 45, 46, 4, 5, 50, -20);
        check("offset", near(off.lon(50), 4, 1e-12) && near(off.lat(-20), 46, 1e-12));
        // Mercator : ancrages independants
        check("(0,0) = centre du monde z5", near(Mercator.lonToPx(0, 5), 4096, 1e-9) && near(Mercator.latToPx(0, 5), 4096, 1e-9));
        int pz = 10;
        int px0 = (int) Math.floor(Mercator.lonToPx(2.3522, pz) / 256), py0 = (int) Math.floor(Mercator.latToPx(48.8566, pz) / 256);
        System.out.println("Paris z10 -> " + px0 + "/" + py0);
        check("tuile Paris z10 = 518/352", px0 == 518 && py0 == 352);
        int lz = 12;
        int lx = (int) Math.floor(Mercator.lonToPx(4.8357, lz) / 256), ly = (int) Math.floor(Mercator.latToPx(45.7640, lz) / 256);
        System.out.println("Lyon z12 -> " + lx + "/" + ly);
        check("tuile Lyon z12 = 2103/1461", lx == 2103 && ly == 1461);
        double px = Mercator.lonToPx(5.1, 17), py = Mercator.latToPx(46.0, 17);
        check("aller-retour Mercator", near(Mercator.pxToLon(px, 17), 5.1, 1e-9) && near(Mercator.pxToLat(py, 17), 46.0, 1e-9));
        try { new GeoMapper(0, 0, 0, 1, 0, 1, 0, 1, 0, 0); check("metadata invalide rejetee", false); }
        catch (IllegalArgumentException e) { check("metadata invalide rejetee", true); }
        // itinéraire : aller-retour sur la même route (demi-tour) -> la progression ne doit pas revenir au premier passage
        int half = 41;
        double[] rl = new double[2 * half - 1], ro = new double[2 * half - 1];
        for (int i = 0; i < half; i++) { rl[i] = 45.5; ro[i] = 5.0 + i * 0.0005; }
        for (int i = 1; i < half; i++) { rl[half - 1 + i] = 45.5; ro[half - 1 + i] = 5.0 + (half - 1 - i) * 0.0005; }
        RouteData rd = new RouteData(rl, ro, 0);
        double[] full = rd.progress(45.5, 5.01);                 // recherche complète : premier passage (aller)
        double[] hint = rd.progress(45.5, 5.01, half + 19);      // on sait qu'on est au retour
        check("progress complet = premier passage (comportement historique)", full[1] < rd.total / 2);
        check("progress avec indice = bon passage (retour)", hint[1] > rd.total / 2 && near(hint[0], 0, 0.5));
        // route longue (700 points) : joueur très loin de la fenêtre -> repli sur la recherche complète
        double[] ll = new double[700], lo = new double[700];
        for (int i = 0; i < 700; i++) { ll[i] = 45.5; lo[i] = 5.0 + i * 0.0001; }
        RouteData lr = new RouteData(ll, lo, 0);
        double[] far = lr.progress(45.5, 5.0 + 650.4 * 0.0001, 10);
        check("repli sur la recherche complete (teleportation)", far[2] == 650 && far[0] < 1.0);
        double[] near2 = lr.progress(45.5, 5.0 + 105.4 * 0.0001, 100);
        check("fenetre : meme resultat que la recherche complete", near2[2] == 105 && near(near2[1], lr.progress(45.5, 5.0 + 105.4 * 0.0001)[1], 1e-6));
        // manoeuvres sur un aller-retour : la 2e (au retour) ne doit pas retomber sur le premier passage
        RouteData sr = new RouteData(rl, ro, 0);
        sr.addStep("depart", null, "", 45.5, 5.0);
        sr.addStep("turn", "uturn", "", 45.5, 5.0 + (half - 1) * 0.0005);   // demi-tour tout au bout
        sr.addStep("turn", "left", "", 45.5, 5.0 + 10 * 0.0005);            // au retour, au même endroit qu'à l'aller
        sr.addStep("arrive", null, "", 45.5, 5.0);
        boolean ordered = true;
        for (int i = 1; i < sr.steps.size(); i++) ordered &= sr.steps.get(i).along() >= sr.steps.get(i - 1).along();
        check("manoeuvres dans l'ordre le long de la route", ordered && sr.steps.get(2).along() > sr.total / 2);
        check("prochaine manoeuvre apres le demi-tour = celle du retour", sr.nextStep(sr.total * 0.6).type().equals("turn")
                && sr.nextStep(sr.total * 0.6).modifier().equals("left"));
        // carte embarquée (metadata.json fourni, projection local) : coin SO et coin NE
        GeoMapper emb = new GeoMapper(0, 155558, 0, 86245, 45.52649446314334, 46.3021177184303,
                4.2910194396972665, 6.301860809326173, 0, 0, false);
        check("carte embarquee : coin SO = 45.5265 / 4.2910", near(emb.lat(86245), 45.52649446314334, 1e-9) && near(emb.lon(0), 4.2910194396972665, 1e-9));
        check("carte embarquee : coin NE = 46.3021 / 6.3019", near(emb.lat(0), 46.3021177184303, 1e-9) && near(emb.lon(155558), 6.301860809326173, 1e-9));
        check("Lyon est dans la carte embarquee", emb.inBounds(emb.x(4.8357), emb.z(45.764)));
        check("Saint-Etienne centre est au sud de la carte (hors zone)", !emb.inBounds(emb.x(4.3872), emb.z(45.4397)));
        // fonds de carte : cycle de la touche B, bouton Satellite|Plan, URLs complètes et sans clé
        check("touche B : Satellite -> Plan IGN -> CARTO -> sombre -> Satellite", MapStyle.SATELLITE.next() == MapStyle.PLAN_IGN
                && MapStyle.PLAN_IGN.next() == MapStyle.VOYAGER && MapStyle.VOYAGER.next() == MapStyle.DARK && MapStyle.DARK.next() == MapStyle.SATELLITE);
        check("bouton Satellite|Plan : plan = Plan IGN", MapStyle.SATELLITE.toggleSatellite() == MapStyle.PLAN_IGN && MapStyle.PLAN_IGN.toggleSatellite() == MapStyle.SATELLITE);
        boolean urls = true;
        for (MapStyle s : MapStyle.values()) {
            urls &= s.url.contains("{z}") && s.url.contains("{x}") && s.url.contains("{y}") && !s.url.toLowerCase().contains("apikey") && !s.url.contains("key=");
            if (s.fallbackUrl != null) urls &= s.fallbackUrl.contains("{z}") && s.fallbackUrl.contains("{x}") && s.fallbackUrl.contains("{y}");
        }
        check("URLs de tuiles : {z}/{x}/{y} presents, aucune cle d'API", urls);
        check("Plan IGN = couche PLANIGNV2 + repli OSM France", MapStyle.PLAN_IGN.url.contains("GEOGRAPHICALGRIDSYSTEMS.PLANIGNV2")
                && MapStyle.PLAN_IGN.fallbackUrl.contains("tile.openstreetmap.fr"));
        System.out.println(fail == 0 ? "TOUS LES TESTS PASSENT" : fail + " ECHEC(S)");
        System.exit(fail);
    }
}
