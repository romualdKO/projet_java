package com.esatic.neondrift.client.render3d;

import com.esatic.neondrift.client.render.Palette;
import com.esatic.neondrift.client.view.AsteroidView;
import com.esatic.neondrift.client.view.RenderState;
import com.esatic.neondrift.client.view.ShipView;
import com.esatic.neondrift.common.GameConstants;
import java.util.Comparator;
import java.util.List;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/** HUD 2D en panneaux « verre » : score/vies, classement, capacité de téléportation, vitesse, radar. */
public class Hud {

    private final Font small = Font.font("Segoe UI", 13);
    private final Font label = Font.font("Segoe UI", FontWeight.BOLD, 11);
    private final Font name = Font.font("Segoe UI", FontWeight.BOLD, 14);
    private final Font score = Font.font("Consolas", FontWeight.BOLD, 32);
    private final Font big = Font.font("Segoe UI", FontWeight.BOLD, 30);

    public void draw(GraphicsContext gc, double w, double h, RenderState st, boolean gameOver, boolean chase,
                     double fps, String status, String objective, double progress) {
        ShipView me = st.local();
        gc.setTextBaseline(VPos.TOP);
        if (me != null) {
            drawLocal(gc, w, h, me, gameOver);
            drawSpeed(gc, w, h, me);
        }
        drawLeaderboard(gc, w, st);
        if (objective != null) {
            drawObjective(gc, w, objective, progress);
        }
        drawRadar(gc, w, h, st);

        gc.setFont(small);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.web("#ffffff", 0.38));
        String info = String.format("FPS %.0f · caméra : %s [C] · pause [Échap]", fps, chase ? "poursuite" : "vue d'ensemble");
        if (status != null && !status.isEmpty()) {
            info += " · " + status;
        }
        gc.fillText(info, 20, h - 42);
        gc.fillText("Z/↑ propulsion · Q/D ←/→ rotation · Espace tir · Shift/E téléportation", 20, h - 24);

        if (gameOver) {
            gc.setFill(Color.web("#000000", 0.5));
            gc.fillRect(0, 0, w, h);
        }
    }

    private void panel(GraphicsContext gc, double x, double y, double w, double h, Color accent) {
        gc.setFill(Color.web("#070b1c", 0.62));
        gc.fillRoundRect(x, y, w, h, 14, 14);
        gc.setStroke(accent.deriveColor(0, 0.8, 1, 0.45));
        gc.setLineWidth(1.2);
        gc.strokeRoundRect(x, y, w, h, 14, 14);
        gc.setFill(accent.deriveColor(0, 1, 1, 0.9));
        gc.fillRoundRect(x + 10, y, 36, 2.5, 2, 2);
    }

    private void drawLocal(GraphicsContext gc, double w, double h, ShipView me, boolean gameOver) {
        Color c = Palette.player(me.color());
        // panneau score + vies
        panel(gc, 18, 18, 230, 96, c);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(label);
        gc.setFill(Color.web("#ffffff", 0.5));
        gc.fillText("SCORE", 34, 30);
        gc.setFont(score);
        gc.setFill(c.interpolate(Color.WHITE, 0.45));
        gc.fillText(String.format("%06d", me.score()), 34, 44);
        gc.setStroke(c);
        gc.setFill(c.deriveColor(0, 1, 1, 0.25));
        gc.setLineWidth(1.8);
        for (int i = 0; i < GameConstants.SHIP_LIVES; i++) {
            double cx = 44 + i * 30;
            double cy = 96;
            double[] xs = {cx, cx - 8, cx, cx + 8};
            double[] ys = {cy - 11, cy + 8, cy + 3, cy + 8};
            if (i < me.lives()) {
                gc.setFill(c);
                gc.fillPolygon(xs, ys, 4);
            } else {
                gc.setStroke(Color.web("#ffffff", 0.25));
                gc.strokePolygon(xs, ys, 4);
                gc.setStroke(c);
            }
        }

        // capacité : téléportation
        double pw = 300;
        double ph = 54;
        double px = (w - pw) / 2;
        double py = h - ph - 54;
        boolean ready = me.teleportCooldown() <= 0;
        double fill = 1 - me.teleportCooldown() / GameConstants.TELEPORT_COOLDOWN;
        Color accent = ready ? c : Color.web("#8a5cff");
        panel(gc, px, py, pw, ph, accent);
        gc.setFont(label);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.web("#ffffff", 0.6));
        gc.fillText("TÉLÉPORTATION", px + 16, py + 12);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFill(ready ? c.interpolate(Color.WHITE, 0.5) : Color.web("#ffffff", 0.5));
        gc.fillText(ready ? "PRÊTE · Shift / E" : String.format("%.1f s", Math.max(0, me.teleportCooldown())),
                px + pw - 16, py + 12);
        double bx = px + 16;
        double bw = pw - 32;
        gc.setFill(Color.web("#ffffff", 0.12));
        gc.fillRoundRect(bx, py + 32, bw, 8, 8, 8);
        gc.setFill(accent);
        gc.fillRoundRect(bx, py + 32, bw * Math.max(0, Math.min(1, fill)), 8, 8, 8);

        if (!me.alive() && me.lives() > 0 && !gameOver) {
            gc.setFont(big);
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setFill(Color.web("#ffffff", 0.7));
            gc.fillText("Réapparition…", w / 2, h / 2 - 20);
        }
    }

    /** Jauge de vitesse, à gauche de la barre de téléportation. */
    private void drawSpeed(GraphicsContext gc, double w, double h, ShipView me) {
        double pw = 150;
        double ph = 54;
        double px = (w - 300) / 2 - pw - 14;
        double py = h - ph - 54;
        if (px < 240) {
            return; // écran trop étroit
        }
        Color c = Palette.player(me.color());
        panel(gc, px, py, pw, ph, c);
        gc.setFont(label);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.web("#ffffff", 0.6));
        gc.fillText("VITESSE", px + 16, py + 12);
        double ratio = Math.min(1, me.speed() / GameConstants.SHIP_MAX_SPEED);
        gc.setFill(Color.web("#ffffff", 0.12));
        gc.fillRoundRect(px + 16, py + 32, pw - 32, 8, 8, 8);
        gc.setFill(ratio > 0.85 ? Color.web("#ffb347") : c);
        gc.fillRoundRect(px + 16, py + 32, (pw - 32) * ratio, 8, 8, 8);
    }

    private void drawObjective(GraphicsContext gc, double w, String text, double progress) {
        double pw = 320;
        double px = (w - pw) / 2;
        panel(gc, px, 18, pw, 58, Color.web("#ffe14d"));
        gc.setFont(label);
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.web("#ffffff", 0.6));
        gc.fillText("OBJECTIF", w / 2, 28);
        gc.setFont(name);
        gc.setFill(Color.web("#ffe14d"));
        gc.fillText(text, w / 2, 41);
        gc.setFill(Color.web("#ffffff", 0.12));
        gc.fillRoundRect(px + 16, 62, pw - 32, 6, 6, 6);
        gc.setFill(Color.web("#ffe14d"));
        gc.fillRoundRect(px + 16, 62, (pw - 32) * Math.max(0, Math.min(1, progress)), 6, 6, 6);
    }

    private void drawLeaderboard(GraphicsContext gc, double w, RenderState st) {
        List<ShipView> sorted = st.ships().stream()
                .sorted(Comparator.comparingInt(ShipView::score).reversed()).toList();
        if (sorted.size() < 2) {
            return;
        }
        double pw = 280;
        double rowH = 26;
        double ph = 34 + sorted.size() * rowH;
        double px = w - pw - 18;
        panel(gc, px, 18, pw, ph, Color.web("#8a5cff"));
        gc.setFont(label);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.web("#ffffff", 0.5));
        gc.fillText("CLASSEMENT", px + 16, 30);
        double y = 50;
        int rank = 1;
        for (ShipView s : sorted) {
            Color c = Palette.player(s.color());
            boolean out = !s.alive() && s.lives() <= 0;
            Color col = out ? c.deriveColor(0, 0.3, 0.7, 0.5) : c;
            gc.setFont(name);
            gc.setTextAlign(TextAlignment.LEFT);
            gc.setFill(Color.web("#ffffff", 0.45));
            gc.fillText(rank + ".", px + 16, y);
            gc.setFill(col);
            gc.fillRoundRect(px + 36, y + 3, 8, 8, 3, 3);
            gc.setFill(out ? Color.web("#ffffff", 0.4) : Color.web("#ffffff", 0.92));
            String n = s.name().length() > 12 ? s.name().substring(0, 12) : s.name();
            gc.fillText(n, px + 52, y);
            gc.setTextAlign(TextAlignment.RIGHT);
            gc.setFill(col.interpolate(Color.WHITE, 0.3));
            gc.fillText(String.valueOf(s.score()), px + pw - 66, y);
            gc.setFill(col);
            gc.fillText(out ? "✕" : "♥".repeat(Math.max(0, s.lives())), px + pw - 14, y);
            y += rowH;
            rank++;
        }
    }

    /** Radar : le monde entier en réduction (rochers par taille, vaisseaux par couleur). */
    private void drawRadar(GraphicsContext gc, double w, double h, RenderState st) {
        double rw = 190;
        double rh = rw * GameConstants.WORLD_HEIGHT / GameConstants.WORLD_WIDTH;
        double rx = w - rw - 18;
        double ry = h - rh - 18;
        gc.setFill(Color.web("#050a1a", 0.66));
        gc.fillRoundRect(rx, ry, rw, rh, 12, 12);
        gc.setStroke(Color.web("#2b7fd6", 0.55));
        gc.setLineWidth(1.2);
        gc.strokeRoundRect(rx, ry, rw, rh, 12, 12);
        gc.setStroke(Color.web("#2b7fd6", 0.15));
        gc.setLineWidth(1);
        gc.strokeLine(rx + rw / 2, ry + 4, rx + rw / 2, ry + rh - 4);
        gc.strokeLine(rx + 4, ry + rh / 2, rx + rw - 4, ry + rh / 2);
        double sx = rw / GameConstants.WORLD_WIDTH;
        double sy = rh / GameConstants.WORLD_HEIGHT;
        for (AsteroidView a : st.asteroids()) {
            double r = 1.6 + a.size();
            gc.setFill(Palette.asteroid(a.size()).deriveColor(0, 0.9, 1.15, 0.85));
            gc.fillOval(rx + a.x() * sx - r, ry + a.y() * sy - r, r * 2, r * 2);
        }
        for (ShipView s : st.ships()) {
            if (!s.alive()) {
                continue;
            }
            Color c = Palette.player(s.color());
            double cx = rx + s.x() * sx;
            double cy = ry + s.y() * sy;
            gc.setFill(c);
            gc.fillOval(cx - 3, cy - 3, 6, 6);
            if (s.id() == st.localId()) {
                gc.setStroke(Color.WHITE);
                gc.setLineWidth(1.4);
                gc.strokeOval(cx - 6, cy - 6, 12, 12);
            }
        }
    }
}
