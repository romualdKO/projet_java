package com.esatic.neondrift.client.render3d;

import com.esatic.neondrift.common.GameConstants;

/**
 * Mathématiques de caméra pures (sans JavaFX), donc testables.
 *
 * <p>Convention : le point de jeu (x, y) devient le point 3D (X = x, Y = -hauteur, Z = -y). L'axe Y de JavaFX
 * pointe vers le bas, donc « haut » = Y négatif ; Z = -y garde la même orientation à l'écran que le jeu 2D.
 * Le repère caméra de JavaFX est : X droite, Y bas, Z vers l'avant.
 */
public final class ViewMath {

    public static final double FOV_DEG = 38;

    // position et base de la caméra dans le monde : right, down, forward
    public double px, py, pz;
    public double rx, ry, rz;
    public double dx, dy, dz;
    public double fx, fy, fz;

    private double width = 1280;
    private double height = 720;
    private double focal = 1;

    public void setViewport(double w, double h) {
        width = w;
        height = h;
        focal = (h / 2) / Math.tan(Math.toRadians(FOV_DEG / 2));
    }

    public double width() {
        return width;
    }

    public double height() {
        return height;
    }

    /** Oriente la caméra depuis (ex,ey,ez) vers (tx,ty,tz), avec le haut du monde = -Y. */
    public void lookAt(double ex, double ey, double ez, double tx, double ty, double tz) {
        px = ex;
        py = ey;
        pz = ez;
        fx = tx - ex;
        fy = ty - ey;
        fz = tz - ez;
        double n = Math.sqrt(fx * fx + fy * fy + fz * fz);
        fx /= n;
        fy /= n;
        fz /= n;
        // right = forward x (0,-1,0)
        rx = fz;
        ry = 0;
        rz = -fx;
        double rn = Math.sqrt(rx * rx + rz * rz);
        rx /= rn;
        rz /= rn;
        // down = forward x right
        dx = fy * rz - fz * ry;
        dy = fz * rx - fx * rz;
        dz = fx * ry - fy * rx;
    }

    /**
     * Projette le point de jeu (gx, gy) à la hauteur h vers l'écran.
     *
     * @param out reçoit {x écran, y écran, échelle en pixels par unité monde}
     * @return faux si le point est derrière la caméra
     */
    public boolean project(double gx, double gy, double h, double[] out) {
        double wx = gx - px;
        double wy = -h - py;
        double wz = -gy - pz;
        double zc = fx * wx + fy * wy + fz * wz;
        if (zc < 1) {
            return false;
        }
        double xc = rx * wx + ry * wy + rz * wz;
        double yc = dx * wx + dy * wy + dz * wz;
        out[0] = width / 2 + focal * xc / zc;
        out[1] = height / 2 + focal * yc / zc;
        out[2] = focal / zc;
        return true;
    }

    /** Pose la caméra « vue d'ensemble » à la distance donnée et inclinée de {@code tilt} radians par rapport à la verticale. */
    public void overview(double dist, double tilt) {
        double cx = GameConstants.WORLD_WIDTH / 2;
        double cz = -GameConstants.WORLD_HEIGHT / 2;
        lookAt(cx, -dist * Math.cos(tilt), cz - dist * Math.sin(tilt), cx, 0, cz);
    }

    /** Plus petite distance pour laquelle tout le monde de jeu tient dans la fenêtre (marge de 3 %). */
    public double fitDistance(double tilt) {
        double[] o = new double[3];
        double[][] corners = {
            {0, 0}, {GameConstants.WORLD_WIDTH, 0},
            {0, GameConstants.WORLD_HEIGHT}, {GameConstants.WORLD_WIDTH, GameConstants.WORLD_HEIGHT}};
        for (double dist = 600; dist < 12000; dist += 20) {
            overview(dist, tilt);
            boolean fits = true;
            for (double[] c : corners) {
                if (!project(c[0], c[1], 0, o)
                        || o[0] < width * 0.015 || o[0] > width * 0.985
                        || o[1] < height * 0.03 || o[1] > height * 0.97) {
                    fits = false;
                    break;
                }
            }
            if (fits) {
                return dist;
            }
        }
        return 12000;
    }
}
