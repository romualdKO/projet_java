package com.esatic.neondrift.client.render3d;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.esatic.neondrift.common.GameConstants;
import javafx.geometry.Point3D;
import javafx.scene.transform.Rotate;
import org.junit.jupiter.api.Test;

class ViewMathTest {

    private static ViewMath overview() {
        ViewMath v = new ViewMath();
        v.setViewport(1280, 720);
        v.overview(v.fitDistance(Math.toRadians(30)), Math.toRadians(30));
        return v;
    }

    @Test
    void worldCenterProjectsToScreenCenter() {
        ViewMath v = overview();
        double[] o = new double[3];
        assertTrue(v.project(GameConstants.WORLD_WIDTH / 2, GameConstants.WORLD_HEIGHT / 2, 0, o));
        assertEquals(640, o[0], 0.5);
        assertEquals(360, o[1], 0.5);
    }

    @Test
    void gameAxesKeepTheirScreenOrientation() {
        ViewMath v = overview();
        double[] a = new double[3];
        double[] b = new double[3];
        v.project(500, 500, 0, a);
        v.project(900, 500, 0, b);
        assertTrue(b[0] > a[0], "x de jeu croissant = vers la droite");
        v.project(900, 800, 0, b);
        assertTrue(b[1] > a[1], "y de jeu croissant = vers le bas");
    }

    @Test
    void wholeWorldFitsInViewport() {
        ViewMath v = overview();
        double[] o = new double[3];
        double[][] corners = {{0, 0}, {1920, 0}, {0, 1080}, {1920, 1080}};
        for (double[] c : corners) {
            assertTrue(v.project(c[0], c[1], 0, o));
            assertTrue(o[0] >= 0 && o[0] <= 1280 && o[1] >= 0 && o[1] <= 720, "coin hors écran");
        }
    }

    @Test
    void closerObjectsAppearLarger() {
        ViewMath v = overview();
        double[] near = new double[3];
        double[] far = new double[3];
        v.project(960, 1080, 0, near); // bas de l'écran (y de jeu élevé) = plus proche de la caméra inclinée
        v.project(960, 0, 0, far);
        assertTrue(near[2] > far[2]);
    }

    @Test
    void heightMovesPointUpOnScreen() {
        ViewMath v = overview();
        double[] ground = new double[3];
        double[] high = new double[3];
        v.project(960, 540, 0, ground);
        v.project(960, 540, 100, high);
        assertTrue(high[1] < ground[1]);
    }

    /** Vérifie la convention de lacet : un nez dirigé à l'angle a doit pointer vers (cos a, 0, -sin a). */
    @Test
    void yawRotationMatchesGameAngle() {
        for (double a : new double[] {0, 0.7, Math.PI / 2, 2.5, -1.2}) {
            Point3D p = new Rotate(Math.toDegrees(a), Rotate.Y_AXIS).transform(new Point3D(1, 0, 0));
            assertEquals(Math.cos(a), p.getX(), 1e-9);
            assertEquals(-Math.sin(a), p.getZ(), 1e-9);
        }
    }
}
