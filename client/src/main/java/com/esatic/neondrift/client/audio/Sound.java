package com.esatic.neondrift.client.audio;

import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;

/**
 * Sons du jeu, entièrement synthétisés en mémoire (aucun fichier audio) : bruitages et musique d'ambiance.
 * Si aucune sortie audio n'est disponible, tout devient silencieux sans erreur.
 */
public final class Sound {

    private static final float RATE = 22050f;
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
    private static final Sound INSTANCE = new Sound();

    private final byte[] shot = synth(0.14, (t, n) -> Math.sin(2 * Math.PI * (900 * t - 3000 * t * t)) * Math.exp(-t * 22));
    private final byte[][] boom = {boom(0.25, 0.9), boom(0.4, 1.0), boom(0.65, 1.2)};
    private final byte[] shipBoom = boom(1.1, 1.6);
    private final byte[] teleport = synth(0.45, (t, n) ->
            Math.sin(2 * Math.PI * (250 * t + 1400 * t * t)) * (0.6 + 0.4 * Math.sin(2 * Math.PI * 30 * t))
                    * Math.sin(Math.PI * t / 0.45));
    private final byte[] respawn = synth(0.5, (t, n) -> {
        double f = t < 0.15 ? 440 : t < 0.3 ? 554 : 659;
        return Math.sin(2 * Math.PI * f * t) * Math.exp(-(t % 0.15) * 9);
    });

    private final AtomicInteger playing = new AtomicInteger();
    private volatile double sfxVolume = 0.7;
    private volatile double musicVolume = 0.35;
    private Clip music;
    private boolean available = true;

    private Sound() { }

    public static Sound get() {
        return INSTANCE;
    }

    public double sfxVolume() {
        return sfxVolume;
    }

    public double musicVolume() {
        return musicVolume;
    }

    public void setSfxVolume(double v) {
        sfxVolume = clamp(v);
    }

    public void setMusicVolume(double v) {
        musicVolume = clamp(v);
        if (music != null) {
            gain(music, musicVolume);
        }
    }

    // ------------------------------------------------------------------ bruitages

    public void shot() {
        play(shot, 0.35);
    }

    /** @param size 1 (petit) à 3 (gros) */
    public void asteroid(int size) {
        play(boom[Math.max(0, Math.min(2, size - 1))], 0.6);
    }

    public void shipDestroyed() {
        play(shipBoom, 0.9);
    }

    public void teleport() {
        play(teleport, 0.55);
    }

    public void respawn() {
        play(respawn, 0.5);
    }

    private void play(byte[] pcm, double level) {
        if (!available || sfxVolume <= 0.001 || playing.get() > 14) {
            return;
        }
        try {
            Clip c = AudioSystem.getClip();
            c.open(FORMAT, pcm, 0, pcm.length);
            gain(c, sfxVolume * level);
            playing.incrementAndGet();
            c.addLineListener(e -> {
                if (e.getType() == LineEvent.Type.STOP) {
                    playing.decrementAndGet();
                    c.close();
                }
            });
            c.start();
        } catch (Exception | LinkageError e) {
            available = false;
        }
    }

    // ------------------------------------------------------------------ musique

    /** Démarre la musique d'ambiance en boucle (sans effet si déjà lancée). */
    public synchronized void startMusic() {
        if (!available || music != null) {
            return;
        }
        try {
            byte[] pcm = pad();
            Clip c = AudioSystem.getClip();
            c.open(FORMAT, pcm, 0, pcm.length);
            gain(c, musicVolume);
            c.loop(Clip.LOOP_CONTINUOUSLY);
            music = c;
        } catch (Exception | LinkageError e) {
            available = false;
        }
    }

    public synchronized void stopMusic() {
        if (music != null) {
            music.close();
            music = null;
        }
    }

    /** Nappe ambiante de 16 s : fréquences entières et modulation lente, donc boucle sans raccord. */
    private static byte[] pad() {
        double[][] chords = {{110, 165, 220, 277}, {98, 147, 196, 247}, {87, 131, 175, 220}, {98, 147, 196, 262}};
        double len = 16;
        return synth(len, (t, n) -> {
            double chord = t / 4;
            int idx = (int) chord % 4;
            double local = (t % 4) / 4;
            double env = Math.sin(Math.PI * local); // fondu entre accords
            double s = 0;
            for (double f : chords[idx]) {
                s += Math.sin(2 * Math.PI * f * t) + 0.5 * Math.sin(2 * Math.PI * (f + 1) * t);
            }
            double lfo = 0.65 + 0.35 * Math.sin(2 * Math.PI * t / 8);
            return s / 10 * env * lfo * 0.7;
        });
    }

    // ------------------------------------------------------------------ synthèse

    private interface Gen {
        double at(double t, int n);
    }

    private static byte[] synth(double seconds, Gen g) {
        int n = (int) (seconds * RATE);
        byte[] out = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            double v = Math.max(-1, Math.min(1, g.at(i / (double) RATE, i)));
            short s = (short) (v * 30000);
            out[2 * i] = (byte) s;
            out[2 * i + 1] = (byte) (s >> 8);
        }
        return out;
    }

    /** Explosion : bruit blanc passe-bas qui s'éteint, avec un grondement grave. */
    private static byte[] boom(double seconds, double power) {
        Random r = new Random(7);
        double[] lp = {0};
        return synth(seconds, (t, n) -> {
            double cutoff = 0.5 / (1 + t * 14);
            lp[0] += (r.nextDouble() * 2 - 1 - lp[0]) * cutoff;
            double env = Math.exp(-t * (5 / power));
            return (lp[0] * 2.2 + Math.sin(2 * Math.PI * (70 - 30 * t) * t) * 0.7) * env;
        });
    }

    private static void gain(Clip c, double v) {
        try {
            FloatControl g = (FloatControl) c.getControl(FloatControl.Type.MASTER_GAIN);
            double db = v <= 0.001 ? g.getMinimum() : 20 * Math.log10(clamp(v));
            g.setValue((float) Math.max(g.getMinimum(), Math.min(g.getMaximum(), db)));
        } catch (IllegalArgumentException ignored) {
            // pas de contrôle de volume sur cette sortie
        }
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
