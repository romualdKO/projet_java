package com.esatic.neondrift.client.render3d;

import com.esatic.neondrift.client.view.RenderState;
import com.esatic.neondrift.client.view.ShipView;
import com.esatic.neondrift.common.physics.WorldWrap;
import java.util.concurrent.ThreadLocalRandom;
import javafx.scene.PerspectiveCamera;
import javafx.scene.transform.Affine;

/**
 * Caméra de la scène 3D. Trois modes : vue d'ensemble inclinée, poursuite derrière le vaisseau local, et
 * « vitrine » (menus) qui contourne lentement les vaisseaux exposés en les décalant vers la droite de l'écran.
 */
public class Camera3D {

    private static final double TILT = Math.toRadians(30);
    private static final double CHASE_BACK = 330;
    private static final double CHASE_HEIGHT = 190;
    private static final double CHASE_AHEAD = 170;

    private final ViewMath view = new ViewMath();
    private final PerspectiveCamera camera = new PerspectiveCamera(true);
    private final Affine pose = new Affine();
    private boolean chase;
    private boolean showcase;
    private double camAngle;
    private boolean chaseInit;
    private double fitDist = 2500;
    private double lastW;
    private double lastH;
    private double clock;

    public Camera3D() {
        camera.setFieldOfView(ViewMath.FOV_DEG);
        camera.setNearClip(5);
        camera.setFarClip(30000);
        camera.getTransforms().setAll(pose);
    }

    public PerspectiveCamera node() {
        return camera;
    }

    public ViewMath view() {
        return view;
    }

    public boolean isChase() {
        return chase;
    }

    public void toggleChase() {
        chase = !chase;
        chaseInit = false;
    }

    /** Active la caméra de vitrine (menus, lobby). */
    public void setShowcase(boolean showcase) {
        this.showcase = showcase;
    }

    public void setViewport(double w, double h) {
        if (w == lastW && h == lastH) {
            return;
        }
        lastW = w;
        lastH = h;
        view.setViewport(w, h);
        fitDist = view.fitDistance(TILT);
    }

    /** Met à jour la pose (avec tremblement d'écran) ; la projection 2D des effets reste cohérente. */
    public void update(RenderState st, double dt, double shake) {
        clock += dt;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double sx = (r.nextDouble() * 2 - 1) * shake;
        double sz = (r.nextDouble() * 2 - 1) * shake;
        ShipView me = st.local();
        if (showcase && !st.ships().isEmpty()) {
            updateShowcase(st);
        } else if (chase && me != null) {
            if (!chaseInit) {
                camAngle = me.angle();
                chaseInit = true;
            }
            camAngle += WorldWrap.shortestDelta(camAngle, me.angle(), 2 * Math.PI) * (1 - Math.exp(-6 * dt));
            double hx = Math.cos(camAngle);
            double hz = -Math.sin(camAngle);
            double x = me.x();
            double z = -me.y();
            view.lookAt(x - hx * CHASE_BACK + sx, -CHASE_HEIGHT, z - hz * CHASE_BACK + sz,
                    x + hx * CHASE_AHEAD + sx, 0, z + hz * CHASE_AHEAD + sz);
        } else {
            view.overview(fitDist, TILT);
            view.px += sx;
            view.pz += sz;
        }
        pose.setToTransform(view.rx, view.dx, view.fx, view.px,
                view.ry, view.dy, view.fy, view.py,
                view.rz, view.dz, view.fz, view.pz);
    }

    /** Orbite lente autour du centre de la vitrine, vue de trois quarts avant, ancrée à droite de l'écran. */
    private void updateShowcase(RenderState st) {
        double cx = 0;
        double cy = 0;
        for (ShipView s : st.ships()) {
            cx += s.x() / st.ships().size();
            cy += s.y() / st.ships().size();
        }
        double sx = cx;
        double sz = -cy;
        double radius = 270 + 38 * st.ships().size();
        double theta = 0.75 + 0.32 * Math.sin(clock * 0.28);
        double ex = sx + radius * Math.cos(theta);
        double ey = -radius * 0.34;
        double ez = sz - radius * Math.sin(theta);
        view.lookAt(ex, ey, ez, sx, 0, sz);
        // décale la cible vers la gauche de la caméra pour que le vaisseau apparaisse à droite de l'écran
        double shift = radius * 0.24;
        view.lookAt(ex, ey, ez, sx - view.rx * shift, 0, sz - view.rz * shift);
    }
}
