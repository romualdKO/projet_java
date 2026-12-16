package com.esatic.neondrift.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.protocol.Message;
import com.esatic.neondrift.common.protocol.MessageCodec;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Vrais sockets locaux : vérifie le scénario complet lobby -> partie -> snapshots -> reconnexion. */
class GameServerIntegrationTest {

    /** Client de test minimal. */
    private static final class TestClient implements AutoCloseable {
        final Socket socket;
        final DataInputStream in;
        final DataOutputStream out;

        TestClient(int port) throws IOException {
            socket = new Socket("127.0.0.1", port);
            socket.setSoTimeout(3000);
            in = new DataInputStream(socket.getInputStream());
            out = new DataOutputStream(socket.getOutputStream());
        }

        void send(Message m) throws IOException {
            out.write(MessageCodec.encode(m));
            out.flush();
        }

        /** Lit jusqu'à trouver un message du type demandé (3 s maximum). */
        <T extends Message> T await(Class<T> type) throws IOException {
            long end = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < end) {
                try {
                    Message m = MessageCodec.read(in);
                    if (type.isInstance(m)) {
                        return type.cast(m);
                    }
                } catch (SocketTimeoutException e) {
                    // on réessaie jusqu'à l'échéance
                }
            }
            throw new AssertionError("message attendu : " + type.getSimpleName());
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }

    private GameServer server;

    @BeforeEach
    void start() throws IOException {
        server = new GameServer(0, 2, 0.3);
        server.start();
    }

    @AfterEach
    void stop() {
        server.close();
    }

    @Test
    void twoPlayersStartAGameAndReceiveSnapshots() throws IOException {
        try (TestClient a = new TestClient(server.port()); TestClient b = new TestClient(server.port())) {
            a.send(new Message.Hello("Ana", 0, ""));
            Message.Welcome wa = a.await(Message.Welcome.class);
            b.send(new Message.Hello("Bob", 0, "")); // même couleur demandée : le serveur doit en attribuer une autre
            Message.Welcome wb = b.await(Message.Welcome.class);
            assertNotEquals(wa.playerId(), wb.playerId());

            a.send(new Message.SetReady(true));
            b.send(new Message.SetReady(true));
            Message.GameStart start = a.await(Message.GameStart.class);
            assertEquals(2, start.players().size());
            assertNotEquals(start.players().get(0).color(), start.players().get(1).color());

            // le client A envoie des entrées ; le snapshot doit acquitter leur numéro de séquence
            Message.Snapshot snap = null;
            for (int seq = 1; seq <= 40; seq++) {
                a.send(new Message.Input(seq, new InputState(true, false, true, true, false)));
            }
            for (int i = 0; i < 60; i++) {
                snap = a.await(Message.Snapshot.class);
                final int myId = wa.playerId();
                if (snap.ships().stream().anyMatch(s -> s.id() == myId && s.lastSeq() == 40)) {
                    break;
                }
            }
            assertEquals(2, snap.ships().size());
            assertTrue(snap.asteroids().size() >= 1);
            final int myId = wa.playerId();
            var mine = snap.ships().stream().filter(s -> s.id() == myId).findFirst().orElseThrow();
            assertEquals(40, mine.lastSeq());
            assertTrue(mine.thrusting());
        }
    }

    @Test
    void lateJoinerIsRejectedWhileGameRuns() throws IOException {
        try (TestClient a = new TestClient(server.port()); TestClient b = new TestClient(server.port())) {
            a.send(new Message.Hello("Ana", 0, ""));
            a.await(Message.Welcome.class);
            b.send(new Message.Hello("Bob", 1, ""));
            b.await(Message.Welcome.class);
            a.send(new Message.SetReady(true));
            b.send(new Message.SetReady(true));
            a.await(Message.GameStart.class);

            try (TestClient late = new TestClient(server.port())) {
                late.send(new Message.Hello("Retard", 2, ""));
                Message.Reject r = late.await(Message.Reject.class);
                assertTrue(r.reason().toLowerCase().contains("cours"));
            }
        }
    }

    @Test
    void playerCanReconnectWithTokenDuringGame() throws IOException {
        try (TestClient a = new TestClient(server.port()); TestClient b = new TestClient(server.port())) {
            a.send(new Message.Hello("Ana", 0, ""));
            Message.Welcome wa = a.await(Message.Welcome.class);
            b.send(new Message.Hello("Bob", 1, ""));
            b.await(Message.Welcome.class);
            a.send(new Message.SetReady(true));
            b.send(new Message.SetReady(true));
            b.await(Message.GameStart.class);

            a.close(); // coupure brutale
            pause(300);

            try (TestClient again = new TestClient(server.port())) {
                again.send(new Message.Hello("peu importe", 5, wa.token()));
                Message.Welcome w2 = again.await(Message.Welcome.class);
                assertEquals(wa.playerId(), w2.playerId(), "même joueur");
                Message.GameStart gs = again.await(Message.GameStart.class);
                assertEquals(2, gs.players().size());
                Message.Snapshot s = again.await(Message.Snapshot.class);
                assertTrue(s.ships().stream().anyMatch(x -> x.id() == wa.playerId() && x.lives() == 3));
            }
        }
    }

    @Test
    void disconnectInLobbyRemovesPlayer() throws IOException {
        try (TestClient a = new TestClient(server.port()); TestClient b = new TestClient(server.port())) {
            a.send(new Message.Hello("Ana", 0, ""));
            a.await(Message.Welcome.class);
            b.send(new Message.Hello("Bob", 1, ""));
            b.await(Message.Welcome.class);
            Message.LobbyState l = b.await(Message.LobbyState.class);
            assertTrue(l.players().size() >= 1);
            a.send(new Message.Leave());
            Message.LobbyState after = null;
            for (int i = 0; i < 10; i++) {
                after = b.await(Message.LobbyState.class);
                if (after.players().size() == 1) {
                    break;
                }
            }
            assertEquals(1, after.players().size());
            assertEquals("Bob", after.players().get(0).name());
        }
    }

    @Test
    void duplicateNamesAreMadeUnique() throws IOException {
        try (TestClient a = new TestClient(server.port()); TestClient b = new TestClient(server.port())) {
            a.send(new Message.Hello("Sam", 0, ""));
            a.await(Message.Welcome.class);
            b.send(new Message.Hello("Sam", 3, ""));
            b.await(Message.Welcome.class);
            Message.LobbyState l = null;
            for (int i = 0; i < 10; i++) {
                l = a.await(Message.LobbyState.class);
                if (l.players().size() == 2) {
                    break;
                }
            }
            assertEquals(2, l.players().size());
            assertNotEquals(l.players().get(0).name(), l.players().get(1).name());
        }
    }

    @Test
    void botsJoinTheGameAndAreAnnounced() throws IOException {
        try (GameServer withBots = new GameServer(0, 1, 0.2, 2, com.esatic.neondrift.common.ai.Difficulty.NORMAL);) {
            withBots.start();
            try (TestClient a = new TestClient(withBots.port())) {
                a.send(new Message.Hello("Ana", 0, ""));
                a.await(Message.Welcome.class);
                a.send(new Message.SetReady(true));
                Message.GameStart gs = a.await(Message.GameStart.class);
                assertEquals(3, gs.players().size(), "1 humain + 2 pilotes IA");
                assertTrue(gs.players().stream().anyMatch(p -> p.name().contains("(IA)")));
                Message.Snapshot s = a.await(Message.Snapshot.class);
                assertEquals(3, s.ships().size());
                assertTrue(s.ships().stream().anyMatch(x -> x.id() >= 1000));
            }
        }
    }

    @Test
    void pingIsAnswered() throws IOException {
        try (TestClient a = new TestClient(server.port())) {
            a.send(new Message.Hello("Ana", 0, ""));
            a.await(Message.Welcome.class);
            a.send(new Message.Ping(777));
            assertEquals(777, assertInstanceOf(Message.Pong.class, a.await(Message.Pong.class)).timestamp());
        }
    }

    private static void pause(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
