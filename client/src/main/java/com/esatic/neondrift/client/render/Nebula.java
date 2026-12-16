package com.esatic.neondrift.client.render;

import com.esatic.neondrift.common.GameConstants;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

/** Fond de nébuleuse pré-rendu une seule fois dans une image (coût nul par frame). */
public class Nebula {

    private final Image image;

    public Nebula() {
        double w = GameConstants.WORLD_WIDTH;
        double h = GameConstants.WORLD_HEIGHT;
        Canvas c = new Canvas(w, h);
        GraphicsContext gc = c.getGraphicsContext2D();
        gc.setFill(Color.web("#04050d"));
        gc.fillRect(0, 0, w, h);
        gc.setGlobalBlendMode(BlendMode.ADD);
        blob(gc, w * 0.22, h * 0.30, 620, Color.web("#7a1fff", 0.30));
        blob(gc, w * 0.78, h * 0.25, 520, Color.web("#00c8ff", 0.20));
        blob(gc, w * 0.62, h * 0.82, 700, Color.web("#ff2f92", 0.18));
        blob(gc, w * 0.10, h * 0.90, 420, Color.web("#2a4bff", 0.22));
        SnapshotParameters p = new SnapshotParameters();
        p.setFill(Color.BLACK);
        image = c.snapshot(p, null);
    }

    private static void blob(GraphicsContext gc, double cx, double cy, double r, Color color) {
        gc.setFill(new RadialGradient(0, 0, cx, cy, r, false, CycleMethod.NO_CYCLE,
                new Stop(0, color), new Stop(1, Color.TRANSPARENT)));
        gc.fillOval(cx - r, cy - r, r * 2, r * 2);
    }

    public void render(GraphicsContext gc) {
        gc.drawImage(image, 0, 0);
    }
}
