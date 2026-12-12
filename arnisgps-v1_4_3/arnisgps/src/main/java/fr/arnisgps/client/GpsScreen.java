package fr.arnisgps.client;

import fr.arnisgps.geo.GeoMapper;
import fr.arnisgps.geo.GeoMath;
import fr.arnisgps.geo.RouteData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/**
 * Grande carte interactive : glisser = déplacer, molette = zoom, clic droit = copier les coordonnées,
 * Maj + clic droit = destination. Interface dessinée sur mesure (cartes et boutons arrondis, bascule Satellite / Plan).
 */
public class GpsScreen extends Screen {
    private static final int C_PILL = 0xDD0F1420;
    private static final int C_HOVER = 0xEE22304F;
    private static final int C_ACCENT = 0xFF3B82F6;
    private static final int C_TEXT = 0xFFE6ECF5;
    private static final int C_DIM = 0xFFA9B6CC;
    private static final int M = 8; // marge

    private record Btn(int x, int y, int w, int h, String label, Runnable action, BooleanSupplier visible) {
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private static int lastZoom = 16;
    private final MapView view = new MapView();
    private final List<Btn> btns = new ArrayList<>();
    private EditBox searchBox;
    private boolean follow = true;
    private boolean pressedOnUi;
    private int segX, segY, segW, segH;
    private int rightControlsW;
    private Component toast;
    private long toastUntil;
    private long lastInfoMs;
    private String routeInfo = "";
    // textes mis en cache (avant : traductions, String.format et mesures de texte recalculés à chaque image)
    private String sLabel = "", pLabel = "", hintText = "";
    private long cardMs;
    private String cardL1 = "", cardL2 = "", cardL3 = "", cardL4;
    private int cardW;

    public GpsScreen() {
        super(Component.translatable("screen.arnisgps.title"));
        view.zoom = lastZoom;
    }

    private static String tr(String key) { return Component.translatable(key).getString(); }

    @Override
    protected void init() {
        btns.clear();
        String typed = searchBox != null ? searchBox.getValue() : "";
        int goW = 28;
        searchBox = new EditBox(font, width - M - goW - 4 - 190, M, 190, 20, Component.translatable("gui.arnisgps.search"));
        searchBox.setHint(Component.translatable("gui.arnisgps.search_hint"));
        searchBox.setMaxLength(100);
        searchBox.setValue(typed);
        addRenderableWidget(searchBox);
        btns.add(new Btn(width - M - goW, M, goW, 20, tr("button.arnisgps.go"), this::doSearch, () -> true));

        int rowY = height - M - 22;
        int recW = 86, clrW = 92;
        btns.add(new Btn(width - M - recW, rowY, recW, 22, tr("button.arnisgps.recenter"), () -> follow = true, () -> true));
        btns.add(new Btn(width - M - recW - 6 - clrW, rowY, clrW, 22, tr("button.arnisgps.clear_dest"),
                ArnisGpsClient::clearDestination, ArnisGpsClient::hasDestination));
        rightControlsW = recW + 6 + clrW + M;
        sLabel = tr("button.arnisgps.satellite");
        pLabel = tr("button.arnisgps.plan");
        hintText = clip(tr("gui.arnisgps.help"), Math.max(60, width - rightControlsW - 2 * M - 16));
        cardMs = 0; // force le recalcul de la carte d'informations

        segW = 156;
        segH = 22;
        segX = width - M - segW;
        segY = rowY - 8 - segH;

        int zy = segY - 8 - 24;
        btns.add(new Btn(width - M - 24, zy, 24, 24, "-", () -> zoomBy(-1, width / 2.0, height / 2.0), () -> true));
        btns.add(new Btn(width - M - 24, zy - 4 - 24, 24, 24, "+", () -> zoomBy(1, width / 2.0, height / 2.0), () -> true));
    }

    private void doSearch() {
        GeoMapper m = ArnisGpsClient.mapper();
        if (m != null) GeoSearch.INSTANCE.search(searchBox.getValue(), m);
    }

    private void showToast(Component c) {
        toast = c;
        toastUntil = System.currentTimeMillis() + 3000;
    }

    private void zoomBy(int d, double mx, double my) {
        if (follow) { mx = width / 2.0; my = height / 2.0; }
        view.zoomAt(view.zoom + d, mx, my);
        lastZoom = view.zoom;
    }

    private static String f(double v) { return String.format(Locale.ROOT, "%.6f", v); }

    private String clip(String s, int w) {
        if (font.width(s) <= w) return s;
        return font.plainSubstrByWidth(s, Math.max(0, w - 8)) + "...";
    }

    private static void card(GuiGraphics gg, int x, int y, int w, int h, int r, int argb) {
        GpsDraw.Batch b = GpsDraw.begin(gg);
        b.color(argb);
        Shapes.roundRect(b, x, y, w, h, r);
        b.end();
    }

    @Override
    public void render(GuiGraphics gg, int mx, int my, float pt) {
        LocalPlayer p = minecraft.player;
        GeoMapper m = ArnisGpsClient.mapper();
        if (p == null || m == null) { super.render(gg, mx, my, pt); return; }

        Vec3 pos = p.getPosition(pt);
        double plat = m.lat(pos.z), plon = m.lon(pos.x);
        if (follow) { view.centerLat = plat; view.centerLon = plon; }

        view.setBounds(0, 0, width, height);
        view.draw(gg, m);
        boolean dest = ArnisGpsClient.hasDestination();
        if (dest) {
            double dxs = view.screenX(ArnisGpsClient.destLon()), dys = view.screenY(ArnisGpsClient.destLat());
            if (dxs > -20 && dxs < width + 20 && dys > -20 && dys < height + 20) {
                GpsDraw.pin(gg, dxs, dys, 0xFF5A5F);
            }
        }
        GpsDraw.playerMarker(gg, view.screenX(plon), view.screenY(plat), p.getYRot(), 0f);

        GeoSearch.Result found = GeoSearch.INSTANCE.takeResult();
        if (found != null) {
            ArnisGpsClient.setDestination(found.lat(), found.lon());
            follow = false;
            view.centerLat = found.lat();
            view.centerLon = found.lon();
            showToast(Component.translatable("gui.arnisgps.found", found.name()));
        } else if (GeoSearch.INSTANCE.takeFailed()) {
            showToast(Component.translatable("gui.arnisgps.not_found"));
        }

        // ---- carte d'informations (haut gauche) : texte recalculé 10 fois par seconde seulement
        long nowMs = System.currentTimeMillis();
        if (nowMs - cardMs > 100) {
            cardMs = nowMs;
            double clat = view.latAt(my), clon = view.lonAt(mx);
            cardL1 = Component.translatable("gui.arnisgps.position", f(plat), f(plon)).getString();
            cardL2 = Component.translatable("gui.arnisgps.mc", String.valueOf(Mth.floor(pos.x)),
                    String.valueOf(Mth.floor(pos.y)), String.valueOf(Mth.floor(pos.z))).getString();
            cardL3 = Component.translatable("gui.arnisgps.cursor", f(clat), f(clon),
                    String.valueOf(Mth.floor(m.x(clon))), String.valueOf(Mth.floor(m.z(clat)))).getString();
            cardL4 = !m.inBounds(pos.x, pos.z) ? tr("gui.arnisgps.outside") : null;
            cardW = Math.max(Math.max(font.width(cardL1), font.width(cardL2)),
                    Math.max(font.width(cardL3), cardL4 == null ? 0 : font.width(cardL4))) + 18;
        }
        int lines = cardL4 == null ? 3 : 4;
        card(gg, M, M, cardW, 10 + lines * 11, 8, C_PILL);
        gg.drawString(font, cardL1, M + 9, M + 6, C_TEXT, false);
        gg.drawString(font, cardL2, M + 9, M + 17, C_DIM, false);
        gg.drawString(font, cardL3, M + 9, M + 28, 0xFF9AD1FF, false);
        if (cardL4 != null) gg.drawString(font, cardL4, M + 9, M + 39, 0xFFFF7A7A, false);

        // ---- itinéraire : résumé + prochaine manoeuvre (haut droite, sous la recherche)
        if (dest) {
            if (nowMs - lastInfoMs > 250) {
                lastInfoMs = nowMs;
                routeInfo = buildRouteInfo(plat, plon);
            }
            int iw = font.width(routeInfo) + 16;
            int ix = width - M - iw, iy = M + 20 + 6;
            card(gg, ix, iy, iw, 15, 7, C_PILL);
            gg.drawString(font, routeInfo, ix + 8, iy + 4, 0xFF7FB2FF, false);
            RouteData.Step step = RouteManager.INSTANCE.nextStep();
            if (step != null) GpsHud.drawTurnCard(gg, font, step, width - M, iy + 15 + 6);
        }

        // ---- boutons arrondis
        for (Btn b : btns) {
            if (!b.visible().getAsBoolean()) continue;
            boolean hov = b.hit(mx, my);
            card(gg, b.x(), b.y(), b.w(), b.h(), Math.min(b.h() / 2, 11), hov ? C_HOVER : C_PILL);
            gg.drawString(font, b.label(), b.x() + (b.w() - font.width(b.label())) / 2, b.y() + (b.h() - 8) / 2, C_TEXT, false);
        }

        // ---- bascule Satellite | Plan
        boolean sat = ArnisGpsClient.style().isSatellite();
        card(gg, segX, segY, segW, segH, 11, C_PILL);
        card(gg, sat ? segX + 2 : segX + segW / 2, segY + 2, segW / 2 - 2, segH - 4, 9, C_ACCENT);
        gg.drawString(font, sLabel, segX + (segW / 2 - font.width(sLabel)) / 2, segY + (segH - 8) / 2, sat ? 0xFFFFFFFF : C_DIM, false);
        gg.drawString(font, pLabel, segX + segW / 2 + (segW / 2 - font.width(pLabel)) / 2, segY + (segH - 8) / 2, sat ? C_DIM : 0xFFFFFFFF, false);

        // ---- bas gauche : attribution + aide
        MapStyle style = ArnisGpsClient.style();
        String attrib = style.isSatellite() ? "\u00A9 IGN \u00B7 Esri World Imagery"
                : style == MapStyle.PLAN_IGN ? "\u00A9 IGN (Plan IGN) \u00B7 \u00A9 OpenStreetMap France (secours)"
                : "\u00A9 OpenStreetMap contributors" + (style == MapStyle.OSM ? "" : " \u00B7 \u00A9 CARTO");
        card(gg, M, height - M - 15, font.width(hintText) + 16, 15, 7, C_PILL);
        gg.drawString(font, hintText, M + 8, height - M - 15 + 4, C_DIM, false);
        gg.drawString(font, attrib, M + 2, height - M - 15 - 12, 0xFFFFFFFF, true);

        if (toast != null && System.currentTimeMillis() < toastUntil) {
            String t = toast.getString();
            int tw = font.width(t) + 20;
            card(gg, (width - tw) / 2, height - M - 50, tw, 17, 8, 0xEE0F2A1A);
            gg.drawString(font, t, (width - tw) / 2 + 10, height - M - 50 + 5, 0xFF7CFC00, false);
        }
        super.render(gg, mx, my, pt); // champ de recherche
    }

    private String buildRouteInfo(double plat, double plon) {
        RouteManager rm = RouteManager.INSTANCE;
        if (rm.ready()) {
            return Component.translatable("gui.arnisgps.route_distance", GeoMath.formatDistance(rm.remainingMeters())).getString()
                    + (rm.remainingSeconds() > 0 ? " \u00B7 " + GeoMath.formatDuration(rm.remainingSeconds()) : "")
                    + " \u00B7 " + ArnisGpsClient.routeMode().label;
        }
        if (rm.status() == RouteManager.Status.LOADING) return tr("gui.arnisgps.route_loading");
        return Component.translatable("gui.arnisgps.dest_direct", GeoMath.formatDistance(
                GeoMath.haversine(plat, plon, ArnisGpsClient.destLat(), ArnisGpsClient.destLon()))).getString();
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (pressedOnUi) return true;
        if (super.mouseDragged(mx, my, button, dx, dy)) return true;
        if (button == 0) {
            follow = false;
            view.panByGui(dx, dy);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        pressedOnUi = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (delta != 0) zoomBy(delta > 0 ? 1 : -1, mx, my);
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (Btn b : btns) {
                if (b.visible().getAsBoolean() && b.hit(mx, my)) {
                    pressedOnUi = true;
                    b.action().run();
                    return true;
                }
            }
            if (mx >= segX && mx < segX + segW && my >= segY && my < segY + segH) {
                pressedOnUi = true;
                boolean sat = ArnisGpsClient.style().isSatellite();
                if (mx < segX + segW / 2.0) {
                    if (!sat) ArnisGpsClient.applyStyle(minecraft, MapStyle.SATELLITE);
                } else if (sat) {
                    ArnisGpsClient.applyStyle(minecraft, MapStyle.PLAN_IGN);
                }
                return true;
            }
        }
        if (super.mouseClicked(mx, my, button)) return true;
        if (button == 1) {
            GeoMapper m = ArnisGpsClient.mapper();
            if (m != null && Screen.hasShiftDown()) {
                ArnisGpsClient.setDestination(view.latAt(my), view.lonAt(mx));
                showToast(Component.translatable("gui.arnisgps.dest_set"));
            } else if (m != null) {
                String s = f(view.latAt(my)) + ", " + f(view.lonAt(mx));
                minecraft.keyboardHandler.setClipboard(s);
                showToast(Component.translatable("gui.arnisgps.copied", s));
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (searchBox != null && searchBox.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { doSearch(); return true; }
            if (key == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
            return super.keyPressed(key, scan, mods); // on tape : M, C, B, +, - ne doivent pas agir
        }
        if (ArnisGpsClient.OPEN_MAP.matches(key, scan)) { onClose(); return true; }
        if (ArnisGpsClient.CYCLE_STYLE.matches(key, scan)) { ArnisGpsClient.toggleSatellite(minecraft); return true; }
        if (key == GLFW.GLFW_KEY_C || key == GLFW.GLFW_KEY_SPACE) { follow = true; return true; }
        if (key == GLFW.GLFW_KEY_KP_ADD || key == GLFW.GLFW_KEY_EQUAL) { zoomBy(1, width / 2.0, height / 2.0); return true; }
        if (key == GLFW.GLFW_KEY_KP_SUBTRACT || key == GLFW.GLFW_KEY_MINUS) { zoomBy(-1, width / 2.0, height / 2.0); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        TileManager.INSTANCE.trim(32); // libère la mémoire GPU quand la grande carte est fermée
    }
}
