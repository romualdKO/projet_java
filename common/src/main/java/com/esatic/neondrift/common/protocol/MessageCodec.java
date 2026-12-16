package com.esatic.neondrift.common.protocol;

import com.esatic.neondrift.common.model.InputState;
import com.esatic.neondrift.common.protocol.Message.AsteroidState;
import com.esatic.neondrift.common.protocol.Message.BulletState;
import com.esatic.neondrift.common.protocol.Message.ScoreEntry;
import com.esatic.neondrift.common.protocol.Message.ShipState;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Sérialisation binaire compacte. Une trame = {@code int longueur} puis {@code octet type} puis le contenu.
 * Les positions et vitesses sont envoyées en {@code float} (suffisant à l'échelle du monde, divise la taille par deux).
 */
public final class MessageCodec {

    /** Taille maximale acceptée pour une trame (protection contre les données corrompues ou malveillantes). */
    public static final int MAX_FRAME = 1 << 20;

    private static final byte HELLO = 1;
    private static final byte WELCOME = 2;
    private static final byte REJECT = 3;
    private static final byte READY = 4;
    private static final byte LOBBY = 5;
    private static final byte START = 6;
    private static final byte INPUT = 7;
    private static final byte SNAPSHOT = 8;
    private static final byte EVENT = 9;
    private static final byte GAME_OVER = 10;
    private static final byte LEAVE = 11;
    private static final byte PING = 12;
    private static final byte PONG = 13;

    private MessageCodec() { }

    // ------------------------------------------------------------------ encodage

    /** Encode un message en trame complète (préfixe de longueur inclus), prête à être écrite sur le flux. */
    public static byte[] encode(Message m) {
        try {
            ByteArrayOutputStream body = new ByteArrayOutputStream(256);
            DataOutputStream out = new DataOutputStream(body);
            write(out, m);
            out.flush();
            ByteArrayOutputStream frame = new ByteArrayOutputStream(body.size() + 4);
            new DataOutputStream(frame).writeInt(body.size());
            body.writeTo(frame);
            return frame.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("encodage impossible", e); // ne peut pas arriver sur un tampon mémoire
        }
    }

    private static void write(DataOutputStream out, Message m) throws IOException {
        switch (m) {
            case Message.Hello h -> {
                out.writeByte(HELLO);
                out.writeUTF(h.name());
                out.writeByte(h.color());
                out.writeUTF(h.token());
            }
            case Message.Welcome w -> {
                out.writeByte(WELCOME);
                out.writeInt(w.playerId());
                out.writeUTF(w.token());
            }
            case Message.Reject r -> {
                out.writeByte(REJECT);
                out.writeUTF(r.reason());
            }
            case Message.SetReady r -> {
                out.writeByte(READY);
                out.writeBoolean(r.ready());
            }
            case Message.LobbyState l -> {
                out.writeByte(LOBBY);
                writePlayers(out, l.players());
                out.writeFloat((float) l.countdown());
            }
            case Message.GameStart s -> {
                out.writeByte(START);
                writePlayers(out, s.players());
            }
            case Message.Input i -> {
                out.writeByte(INPUT);
                out.writeInt(i.seq());
                out.writeByte(pack(i.input()));
            }
            case Message.Snapshot s -> writeSnapshot(out, s);
            case Message.Event e -> {
                out.writeByte(EVENT);
                out.writeByte(e.kind());
                out.writeInt(e.id());
                out.writeByte(e.size());
                out.writeFloat((float) e.x());
                out.writeFloat((float) e.y());
                out.writeFloat((float) e.a());
                out.writeFloat((float) e.b());
            }
            case Message.GameOver g -> {
                out.writeByte(GAME_OVER);
                out.writeByte(g.scores().size());
                for (ScoreEntry s : g.scores()) {
                    out.writeInt(s.playerId());
                    out.writeUTF(s.name());
                    out.writeByte(s.color());
                    out.writeInt(s.score());
                }
            }
            case Message.Leave l -> out.writeByte(LEAVE);
            case Message.Ping p -> {
                out.writeByte(PING);
                out.writeLong(p.timestamp());
            }
            case Message.Pong p -> {
                out.writeByte(PONG);
                out.writeLong(p.timestamp());
            }
        }
    }

    private static void writePlayers(DataOutputStream out, List<PlayerInfo> players) throws IOException {
        out.writeByte(players.size());
        for (PlayerInfo p : players) {
            out.writeInt(p.id());
            out.writeUTF(p.name());
            out.writeByte(p.color());
            out.writeBoolean(p.ready());
            out.writeBoolean(p.connected());
        }
    }

    private static void writeSnapshot(DataOutputStream out, Message.Snapshot s) throws IOException {
        out.writeByte(SNAPSHOT);
        out.writeInt(s.tick());
        out.writeByte(s.ships().size());
        for (ShipState e : s.ships()) {
            out.writeInt(e.id());
            out.writeFloat((float) e.x());
            out.writeFloat((float) e.y());
            out.writeFloat((float) e.vx());
            out.writeFloat((float) e.vy());
            out.writeFloat((float) e.angle());
            out.writeByte(e.lives());
            out.writeInt(e.score());
            out.writeByte((e.alive() ? 1 : 0) | (e.thrusting() ? 2 : 0));
            out.writeFloat((float) e.invulnerable());
            out.writeFloat((float) e.teleportCooldown());
            out.writeInt(e.lastSeq());
        }
        out.writeShort(s.asteroids().size());
        for (AsteroidState a : s.asteroids()) {
            out.writeInt(a.id());
            out.writeByte(a.size());
            out.writeFloat((float) a.x());
            out.writeFloat((float) a.y());
            out.writeFloat((float) a.angle());
        }
        out.writeShort(s.bullets().size());
        for (BulletState b : s.bullets()) {
            out.writeInt(b.id());
            out.writeFloat((float) b.x());
            out.writeFloat((float) b.y());
            out.writeFloat((float) b.vx());
            out.writeFloat((float) b.vy());
        }
    }

    private static int pack(InputState i) {
        return (i.thrust() ? 1 : 0) | (i.left() ? 2 : 0) | (i.right() ? 4 : 0) | (i.fire() ? 8 : 0)
                | (i.teleport() ? 16 : 0);
    }

    private static InputState unpack(int f) {
        return new InputState((f & 1) != 0, (f & 2) != 0, (f & 4) != 0, (f & 8) != 0, (f & 16) != 0);
    }

    // ------------------------------------------------------------------ décodage

    /** Lit une trame sur le flux (bloquant). Lance {@link IOException} si le flux est fermé ou la trame invalide. */
    public static Message read(DataInputStream in) throws IOException {
        int len = in.readInt();
        if (len < 1 || len > MAX_FRAME) {
            throw new IOException("longueur de trame invalide : " + len);
        }
        byte[] buf = new byte[len];
        in.readFully(buf);
        return decodeBody(buf);
    }

    /** Décode une trame complète déjà en mémoire (préfixe de longueur inclus). Utile aux tests. */
    public static Message decode(byte[] frame) throws IOException {
        return read(new DataInputStream(new ByteArrayInputStream(frame)));
    }

    private static Message decodeBody(byte[] body) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(body));
        byte type = in.readByte();
        return switch (type) {
            case HELLO -> new Message.Hello(in.readUTF(), in.readByte(), in.readUTF());
            case WELCOME -> new Message.Welcome(in.readInt(), in.readUTF());
            case REJECT -> new Message.Reject(in.readUTF());
            case READY -> new Message.SetReady(in.readBoolean());
            case LOBBY -> new Message.LobbyState(readPlayers(in), in.readFloat());
            case START -> new Message.GameStart(readPlayers(in));
            case INPUT -> new Message.Input(in.readInt(), unpack(in.readByte()));
            case SNAPSHOT -> readSnapshot(in);
            case EVENT -> new Message.Event(in.readByte(), in.readInt(), in.readByte(),
                    in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
            case GAME_OVER -> {
                int n = in.readByte();
                List<ScoreEntry> list = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    list.add(new ScoreEntry(in.readInt(), in.readUTF(), in.readByte(), in.readInt()));
                }
                yield new Message.GameOver(list);
            }
            case LEAVE -> new Message.Leave();
            case PING -> new Message.Ping(in.readLong());
            case PONG -> new Message.Pong(in.readLong());
            default -> throw new IOException("type de message inconnu : " + type);
        };
    }

    private static List<PlayerInfo> readPlayers(DataInputStream in) throws IOException {
        int n = in.readByte();
        List<PlayerInfo> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(new PlayerInfo(in.readInt(), in.readUTF(), in.readByte(), in.readBoolean(), in.readBoolean()));
        }
        return list;
    }

    private static Message.Snapshot readSnapshot(DataInputStream in) throws IOException {
        int tick = in.readInt();
        int ns = in.readByte();
        List<ShipState> ships = new ArrayList<>(ns);
        for (int i = 0; i < ns; i++) {
            int id = in.readInt();
            double x = in.readFloat();
            double y = in.readFloat();
            double vx = in.readFloat();
            double vy = in.readFloat();
            double angle = in.readFloat();
            int lives = in.readByte();
            int score = in.readInt();
            int flags = in.readByte();
            double inv = in.readFloat();
            double tp = in.readFloat();
            int seq = in.readInt();
            ships.add(new ShipState(id, x, y, vx, vy, angle, lives, score, (flags & 1) != 0, (flags & 2) != 0,
                    inv, tp, seq));
        }
        int na = in.readShort();
        List<AsteroidState> asteroids = new ArrayList<>(na);
        for (int i = 0; i < na; i++) {
            asteroids.add(new AsteroidState(in.readInt(), in.readByte(), in.readFloat(), in.readFloat(),
                    in.readFloat()));
        }
        int nb = in.readShort();
        List<BulletState> bullets = new ArrayList<>(nb);
        for (int i = 0; i < nb; i++) {
            bullets.add(new BulletState(in.readInt(), in.readFloat(), in.readFloat(), in.readFloat(),
                    in.readFloat()));
        }
        return new Message.Snapshot(tick, ships, asteroids, bullets);
    }
}
