package com.esatic.neondrift.common.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.physics.WorldWrap;
import com.esatic.neondrift.common.protocol.Message.AsteroidState;
import com.esatic.neondrift.common.protocol.Message.BulletState;
import com.esatic.neondrift.common.protocol.Message.ScoreEntry;
import com.esatic.neondrift.common.protocol.Message.ShipState;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class MessageCodecTest {

    private static Message roundTrip(Message m) throws IOException {
        return MessageCodec.decode(MessageCodec.encode(m));
    }

    @Test
    void simpleMessagesRoundTripExactly() throws IOException {
        List<Message> messages = List.of(
                new Message.Hello("Zoé", 3, "abc-123"),
                new Message.Welcome(7, "tok"),
                new Message.Reject("Partie en cours"),
                new Message.SetReady(true),
                new Message.Input(42, new InputState(true, false, true, true, false)),
                new Message.Event(Message.EventKind.TELEPORT, 2, 0, 100.5, 200.25, 10, 20),
                new Message.Leave(),
                new Message.Ping(123456789L),
                new Message.Pong(987654321L));
        for (Message m : messages) {
            if (m instanceof Message.Event e) {
                Message.Event d = assertInstanceOf(Message.Event.class, roundTrip(e));
                assertEquals(e.kind(), d.kind());
                assertEquals(e.x(), d.x(), 1e-4);
                assertEquals(e.y(), d.y(), 1e-4);
            } else {
                assertEquals(m, roundTrip(m));
            }
        }
    }

    @Test
    void everyInputCombinationSurvives() throws IOException {
        for (int f = 0; f < 32; f++) {
            InputState in = new InputState((f & 1) != 0, (f & 2) != 0, (f & 4) != 0, (f & 8) != 0, (f & 16) != 0);
            Message.Input d = assertInstanceOf(Message.Input.class, roundTrip(new Message.Input(f, in)));
            assertEquals(in, d.input());
            assertEquals(f, d.seq());
        }
    }

    @Test
    void lobbyAndStartCarryPlayers() throws IOException {
        List<PlayerInfo> players = List.of(new PlayerInfo(1, "Ana", 0, true, true),
                new PlayerInfo(2, "Bob", 5, false, false));
        Message.LobbyState l = assertInstanceOf(Message.LobbyState.class,
                roundTrip(new Message.LobbyState(players, 2.5)));
        assertEquals(players, l.players());
        assertEquals(2.5, l.countdown(), 1e-6);
        assertEquals(players, assertInstanceOf(Message.GameStart.class,
                roundTrip(new Message.GameStart(players))).players());
    }

    @Test
    void snapshotRoundTripWithinFloatPrecision() throws IOException {
        Message.Snapshot s = new Message.Snapshot(1234,
                List.of(new ShipState(1, 960.5, 540.25, -120.5, 33.3, 1.5708, 2, 450, true, true, 1.25, 3.5, 99),
                        new ShipState(2, 10, 20, 0, 0, 0, 0, 0, false, false, 0, 0, 0)),
                List.of(new AsteroidState(10, 3, 100, 200, 0.5), new AsteroidState(11, 1, 5, 6, 3.0)),
                List.of(new BulletState(20, 300, 400, 900, -50)));
        Message.Snapshot d = assertInstanceOf(Message.Snapshot.class, roundTrip(s));

        assertEquals(1234, d.tick());
        assertEquals(2, d.ships().size());
        ShipState a = d.ships().get(0);
        assertEquals(960.5, a.x(), 1e-3);
        assertEquals(-120.5, a.vx(), 1e-3);
        assertEquals(1.5708, a.angle(), 1e-4);
        assertEquals(2, a.lives());
        assertEquals(450, a.score());
        assertTrue(a.alive() && a.thrusting());
        assertEquals(99, a.lastSeq());
        assertTrue(!d.ships().get(1).alive() && !d.ships().get(1).thrusting());
        assertEquals(3, d.asteroids().get(0).size());
        assertEquals(1, d.asteroids().get(1).size());
        assertEquals(900, d.bullets().get(0).vx(), 1e-3);
    }

    @Test
    void gameOverKeepsScoreboardOrder() throws IOException {
        List<ScoreEntry> scores = List.of(new ScoreEntry(2, "Bob", 1, 900), new ScoreEntry(1, "Ana", 0, 400));
        assertEquals(scores, assertInstanceOf(Message.GameOver.class, roundTrip(new Message.GameOver(scores))).scores());
    }

    @Test
    void invalidFramesAreRejected() {
        assertThrows(IOException.class, () -> MessageCodec.read(stream(new byte[] {0, 0, 0, 0})), "longueur 0");
        assertThrows(IOException.class, () -> MessageCodec.read(stream(new byte[] {0x7f, 0, 0, 0})), "trop grande");
        assertThrows(IOException.class, () -> MessageCodec.read(stream(new byte[] {0, 0, 0, 1, 99})), "type inconnu");
        assertThrows(IOException.class, () -> MessageCodec.read(stream(new byte[] {0, 0, 0, 10, 1})), "tronquée");
    }

    @Test
    void framesCanBeReadBackToBack() throws IOException {
        byte[] a = MessageCodec.encode(new Message.Ping(1));
        byte[] b = MessageCodec.encode(new Message.Ping(2));
        byte[] both = new byte[a.length + b.length];
        System.arraycopy(a, 0, both, 0, a.length);
        System.arraycopy(b, 0, both, a.length, b.length);
        DataInputStream in = stream(both);
        assertEquals(new Message.Ping(1), MessageCodec.read(in));
        assertEquals(new Message.Ping(2), MessageCodec.read(in));
    }

    @Test
    void wrappedLerpTakesShortestPathAcrossEdge() {
        assertEquals(5, WorldWrap.lerp(95, 15, 0.5, 100), 1e-9);
        assertEquals(5, WorldWrap.lerp(15, 95, 0.5, 100), 1e-9); // même chemin dans l'autre sens
        assertEquals(10, WorldWrap.lerp(0, 20, 0.5, 100), 1e-9);
    }

    private static DataInputStream stream(byte[] bytes) {
        return new DataInputStream(new ByteArrayInputStream(bytes));
    }
}
