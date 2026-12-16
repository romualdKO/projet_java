package com.esatic.neondrift.client.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.esatic.neondrift.client.view.RenderState;
import com.esatic.neondrift.client.view.ShipView;
import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.sim.GameListener;
import com.esatic.neondrift.server.GameServer;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Deux vrais clients ({@link NetGame}) face à un vrai serveur : lobby, partie, prédiction, événements. */
class NetGameIntegrationTest {

    private static final InputState THRUST_AND_FIRE = new InputState(true, false, false, true, false);

    private GameServer server;
    private NetGame a;
    private NetGame b;
    private final AtomicInteger shots = new AtomicInteger();

    @BeforeEach
    void start() throws IOException {
        server = new GameServer(0, 2, 0.3);
        server.start();
        GameListener counting = new GameListener() {
            @Override
            public void onShot(com.esatic.neondrift.common.model.Ship ship) {
                shots.incrementAndGet();
            }
        };
        a = new NetGame("127.0.0.1", server.port(), "Ana", 1, counting);
        b = new NetGame("127.0.0.1", server.port(), "Bob", 1, new GameListener() { });
        a.connect();
        b.connect();
    }

    @AfterEach
    void stop() {
        a.leave();
        b.leave();
        server.close();
    }

    private void pumpUntil(BooleanSupplier condition, String what) {
        long end = System.currentTimeMillis() + 6000;
        while (System.currentTimeMillis() < end) {
            a.pump();
            b.pump();
            if (condition.getAsBoolean()) {
                return;
            }
            sleep(10);
        }
        throw new AssertionError("délai dépassé : " + what + " (a=" + a.phase() + ", b=" + b.phase() + ")");
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    void bothPlayersSeeEachOtherInTheLobbyWithDifferentColors() {
        pumpUntil(() -> a.lobby().size() == 2 && b.lobby().size() == 2, "les deux joueurs voient 2 joueurs");
        assertNotEquals(a.myId(), b.myId());
        assertNotEquals(a.lobby().get(0).color(), a.lobby().get(1).color(), "couleurs distinctes");
    }

    /** Reproduit l'option de développement --autoready : SetReady renvoyé à chaque image, dès le lobby. */
    @Test
    void readySpammedEveryFrameStillLetsBothPlayersMeet() {
        long end = System.currentTimeMillis() + 6000;
        while (System.currentTimeMillis() < end
                && !(a.phase() == NetGame.Phase.PLAYING && b.phase() == NetGame.Phase.PLAYING)) {
            a.pump();
            b.pump();
            if (a.phase() == NetGame.Phase.LOBBY) {
                a.setReady(true);
            }
            if (b.phase() == NetGame.Phase.LOBBY) {
                b.setReady(true);
            }
            sleep(16);
        }
        assertEquals(NetGame.Phase.PLAYING, a.phase(), "A en partie");
        assertEquals(NetGame.Phase.PLAYING, b.phase(), "B en partie");
        assertEquals(2, a.lobby().size());
    }

    @Test
    void gameStartsAndBothClientsReceiveBothShips() {
        pumpUntil(() -> a.phase() == NetGame.Phase.LOBBY && b.phase() == NetGame.Phase.LOBBY, "lobby");
        a.setReady(true);
        b.setReady(true);
        pumpUntil(() -> a.phase() == NetGame.Phase.PLAYING && b.phase() == NetGame.Phase.PLAYING, "partie lancée");

        // 90 ticks (1,5 s) de poussée + tir sur A, rythmés comme la vraie boucle
        for (int i = 0; i < 90; i++) {
            a.tick(THRUST_AND_FIRE);
            b.tick(InputState.NONE);
            a.pump();
            b.pump();
            sleep(16);
        }
        pumpUntil(() -> a.state().ships().size() == 2 && b.state().ships().size() == 2, "2 vaisseaux visibles");

        RenderState seenByB = b.state();
        ShipView anaForB = seenByB.ships().stream().filter(s -> s.id() == a.myId()).findFirst().orElseThrow();
        ShipView anaForA = a.state().local();
        assertTrue(anaForB.thrusting() || anaForB.speed() > 50, "B voit A accélérer");
        assertTrue(anaForA.vx() * anaForA.vx() + anaForA.vy() * anaForA.vy() > 100, "A est en mouvement");
        assertEquals("Ana", anaForA.name());
        assertTrue(shots.get() > 0, "les événements de tir arrivent au listener de A");
        assertTrue(a.rttMillis() >= 0);
    }

    @Test
    void localPredictionFollowsServerWithoutDriftingAway() {
        pumpUntil(() -> a.phase() == NetGame.Phase.LOBBY && b.phase() == NetGame.Phase.LOBBY, "lobby");
        a.setReady(true);
        b.setReady(true);
        pumpUntil(() -> a.phase() == NetGame.Phase.PLAYING, "partie lancée");
        for (int i = 0; i < 120; i++) {
            a.tick(new InputState(true, false, i % 40 < 20, false, false));
            a.pump();
            sleep(16);
        }
        // laisse arriver les derniers snapshots puis compare avec ce que B voit de A (état serveur interpolé)
        for (int i = 0; i < 30; i++) {
            a.pump();
            b.pump();
            sleep(16);
        }
        ShipView mine = a.state().local();
        ShipView seen = b.state().ships().stream().filter(s -> s.id() == a.myId()).findFirst().orElseThrow();
        double dx = Math.abs(mine.x() - seen.x());
        double dy = Math.abs(mine.y() - seen.y());
        dx = Math.min(dx, 1920 - dx);
        dy = Math.min(dy, 1080 - dy);
        assertTrue(Math.hypot(dx, dy) < 120, "prédiction locale proche de l'état serveur : " + Math.hypot(dx, dy));
    }
}
