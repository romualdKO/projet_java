package com.esatic.neondrift.client.game;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.Consumer;
import net.java.games.input.Component;
import net.java.games.input.Controller;
import net.java.games.input.ControllerEnvironment;

/**
 * Manettes via JInput : toutes les manettes branchées sont lues ensemble (Xbox, PlayStation, génériques…).
 * La rotation suit le stick gauche et la croix, quel que soit le modèle. Les autres actions ont une
 * disposition par défaut mais peuvent être réassignées bouton par bouton dans les Options (« apprentissage »),
 * ce qui couvre les manettes dont la numérotation diffère.
 */
public final class Gamepad {

    /** Actions affectables à un bouton de manette. */
    public enum Pad {
        THRUST("Propulsion"), FIRE("Tir"), TELEPORT("Téléportation"), PAUSE("Pause");

        private final String label;

        Pad(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** Lecture instantanée. */
    public record Reading(boolean thrust, boolean left, boolean right, boolean fire, boolean teleport,
                          boolean start) {
        static final Reading NONE = new Reading(false, false, false, false, false, false);
    }

    private static final String[] NATIVES = {"jinput-raw_64.dll", "jinput-dx8_64.dll", "libjinput-linux64.so",
        "libjinput-osx.jnilib"};
    private static final Path FILE = Path.of(System.getProperty("user.home"), ".neondrift", "pad.properties");
    private static final Map<Pad, List<String>> DEFAULTS = new EnumMap<>(Pad.class);

    static {
        DEFAULTS.put(Pad.THRUST, List.of("0", "z", "rz"));
        DEFAULTS.put(Pad.FIRE, List.of("2", "5"));
        DEFAULTS.put(Pad.TELEPORT, List.of("1", "4"));
        DEFAULTS.put(Pad.PAUSE, List.of("7"));
    }

    private volatile List<Controller> pads = List.of();
    private final Map<Pad, String> custom = new EnumMap<>(Pad.class);
    private Pad learning;
    private Consumer<String> onLearned;
    private boolean lastStart;

    public Gamepad() {
        loadMapping();
    }

    /** Cherche les manettes en tâche de fond (l'énumération peut être lente). */
    public void startDetection() {
        Thread t = new Thread(() -> {
            try {
                extractNatives();
                List<Controller> found = new ArrayList<>();
                for (Controller c : ControllerEnvironment.getDefaultEnvironment().getControllers()) {
                    if (c.getType() == Controller.Type.GAMEPAD || c.getType() == Controller.Type.STICK) {
                        found.add(c);
                    }
                }
                pads = found;
            } catch (Throwable e) {
                pads = List.of(); // pas de manette ou natif indisponible : clavier seulement
            }
        }, "gamepad-detect");
        t.setDaemon(true);
        t.start();
    }

    public boolean connected() {
        return !pads.isEmpty();
    }

    public String name() {
        return String.join(", ", pads.stream().map(Controller::getName).toList());
    }

    /** Bouton actuellement associé à l'action (« auto » = disposition par défaut). */
    public String mappingOf(Pad p) {
        return custom.getOrDefault(p, "auto");
    }

    /** Le prochain bouton pressé sur n'importe quelle manette sera associé à {@code p}. */
    public void learn(Pad p, Consumer<String> done) {
        learning = p;
        onLearned = done;
    }

    public void resetMapping() {
        custom.clear();
        saveMapping();
    }

    // ------------------------------------------------------------------ lecture

    /** Lit l'état de toutes les manettes ; {@code start} n'est vrai qu'au front montant. */
    public Reading read() {
        List<Controller> list = pads;
        if (list.isEmpty()) {
            return Reading.NONE;
        }
        boolean thrust = false;
        boolean left = false;
        boolean right = false;
        boolean fire = false;
        boolean tele = false;
        boolean start = false;
        for (Controller c : list) {
            Map<String, Float> v = poll(c);
            if (v == null) {
                continue;
            }
            float x = v.getOrDefault("x", 0f);
            float pov = v.getOrDefault("pov", 0f);
            left |= x < -0.35f || pov == Component.POV.LEFT || pov == Component.POV.UP_LEFT
                    || pov == Component.POV.DOWN_LEFT;
            right |= x > 0.35f || pov == Component.POV.RIGHT || pov == Component.POV.UP_RIGHT
                    || pov == Component.POV.DOWN_RIGHT;
            thrust |= active(Pad.THRUST, v) || v.getOrDefault("y", 0f) < -0.6f && !custom.containsKey(Pad.THRUST);
            fire |= active(Pad.FIRE, v);
            tele |= active(Pad.TELEPORT, v);
            start |= active(Pad.PAUSE, v);
            if (learning != null) {
                learnFrom(v);
            }
        }
        boolean edge = start && !lastStart;
        lastStart = start;
        return new Reading(thrust, left, right, fire, tele, edge);
    }

    private void learnFrom(Map<String, Float> v) {
        for (Map.Entry<String, Float> e : v.entrySet()) {
            String id = e.getKey();
            boolean candidate = id.chars().allMatch(Character::isDigit) || id.equals("z") || id.equals("rz")
                    || id.equals("rx") || id.equals("ry");
            if (candidate && Math.abs(e.getValue()) > 0.6f) {
                custom.put(learning, id);
                saveMapping();
                Consumer<String> cb = onLearned;
                learning = null;
                onLearned = null;
                if (cb != null) {
                    cb.accept(id);
                }
                return;
            }
        }
    }

    private boolean active(Pad p, Map<String, Float> v) {
        String mapped = custom.get(p);
        List<String> ids = mapped != null ? List.of(mapped) : DEFAULTS.get(p);
        for (String id : ids) {
            Float f = v.get(id);
            if (f != null && Math.abs(f) > 0.5f) {
                return true;
            }
        }
        return false;
    }

    private static Map<String, Float> poll(Controller c) {
        try {
            if (!c.poll()) {
                return null;
            }
            Map<String, Float> m = new HashMap<>();
            for (Component comp : c.getComponents()) {
                m.put(comp.getIdentifier().getName(), comp.getPollData());
            }
            return m;
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ fichiers

    private void loadMapping() {
        if (Files.isReadable(FILE)) {
            try (InputStream in = Files.newInputStream(FILE)) {
                Properties p = new Properties();
                p.load(in);
                for (Pad pad : Pad.values()) {
                    String v = p.getProperty(pad.name());
                    if (v != null) {
                        custom.put(pad, v);
                    }
                }
            } catch (IOException ignored) {
                custom.clear();
            }
        }
    }

    private void saveMapping() {
        try {
            Files.createDirectories(FILE.getParent());
            Properties p = new Properties();
            custom.forEach((k, v) -> p.setProperty(k.name(), v));
            try (OutputStream out = Files.newOutputStream(FILE)) {
                p.store(out, "NEON DRIFT - manette");
            }
        } catch (IOException ignored) {
            // facultatif
        }
    }

    private static void extractNatives() throws IOException {
        Path dir = Files.createTempDirectory("neondrift-natives");
        dir.toFile().deleteOnExit();
        for (String n : NATIVES) {
            try (InputStream in = Gamepad.class.getClassLoader().getResourceAsStream(n)) {
                if (in != null) {
                    Path f = dir.resolve(n);
                    Files.copy(in, f);
                    f.toFile().deleteOnExit();
                }
            }
        }
        System.setProperty("net.java.games.input.librarypath", dir.toString());
    }
}
