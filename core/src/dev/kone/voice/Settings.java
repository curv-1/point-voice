package dev.kone.voice;

import java.io.*;
import java.util.*;

/** What the player chose, kept in one properties file. Read by the audio threads. */
public final class Settings {

    public volatile String microphone = "";
    public volatile String speakers = "";
    public volatile float micGain = 1;
    public volatile float volume = 1;
    /** Talk whenever the microphone is loud enough, instead of holding the key. */
    public volatile boolean voiceActivation;
    /** 0 to 1 on the level meter's scale. */
    public volatile float threshold = 0.35f;
    public volatile boolean noiseSuppression = true;
    public volatile boolean muted;
    public volatile boolean deafened;
    public volatile boolean hud = true;
    public volatile boolean overheadIcons = true;
    /** Per speaker, 0 (muted) to 2; absent means 1. */
    private final Map<UUID, Float> volumes = new HashMap<UUID, Float>();
    private final File file;

    public Settings(File file) {
        this.file = file;
        load();
    }

    public synchronized float volumeOf(UUID speaker) {
        Float value = volumes.get(speaker);
        return value == null ? 1 : value;
    }

    public synchronized void setVolume(UUID speaker, float value) {
        if (Math.abs(value - 1) < 0.005f) {
            volumes.remove(speaker);
        } else {
            volumes.put(speaker, clamp(value, 0, 2));
        }
    }

    private void load() {
        if (file == null || !file.isFile()) {
            return;
        }
        Properties p = new Properties();
        try {
            InputStream in = new FileInputStream(file);
            try {
                p.load(new InputStreamReader(in, "UTF-8"));
            } finally {
                in.close();
            }
        } catch (IOException e) {
            System.err.println("[voice] settings not read: " + e.getMessage());
            return;
        }
        microphone = p.getProperty("microphone", "");
        speakers = p.getProperty("speakers", "");
        micGain = number(p, "micGain", micGain, 0, 3);
        volume = number(p, "volume", volume, 0, 2);
        threshold = number(p, "threshold", threshold, 0, 1);
        voiceActivation = flag(p, "voiceActivation", voiceActivation);
        noiseSuppression = flag(p, "noiseSuppression", noiseSuppression);
        muted = flag(p, "muted", muted);
        deafened = flag(p, "deafened", deafened);
        hud = flag(p, "hud", hud);
        overheadIcons = flag(p, "overheadIcons", overheadIcons);
        for (String key : p.stringPropertyNames()) {
            if (key.startsWith("player.")) {
                try {
                    volumes.put(UUID.fromString(key.substring(7)), number(p, key, 1, 0, 2));
                } catch (IllegalArgumentException ignored) {
                    // a hand-edited line
                }
            }
        }
    }

    public synchronized void save() {
        if (file == null) {
            return;
        }
        Properties p = new Properties();
        p.setProperty("microphone", microphone);
        p.setProperty("speakers", speakers);
        p.setProperty("micGain", String.valueOf(micGain));
        p.setProperty("volume", String.valueOf(volume));
        p.setProperty("threshold", String.valueOf(threshold));
        p.setProperty("voiceActivation", String.valueOf(voiceActivation));
        p.setProperty("noiseSuppression", String.valueOf(noiseSuppression));
        p.setProperty("muted", String.valueOf(muted));
        p.setProperty("deafened", String.valueOf(deafened));
        p.setProperty("hud", String.valueOf(hud));
        p.setProperty("overheadIcons", String.valueOf(overheadIcons));
        for (Map.Entry<UUID, Float> entry : volumes.entrySet()) {
            p.setProperty("player." + entry.getKey(), String.valueOf(entry.getValue()));
        }
        try {
            OutputStream out = new FileOutputStream(file);
            try {
                p.store(new OutputStreamWriter(out, "UTF-8"), "Point Voice");
            } finally {
                out.close();
            }
        } catch (IOException e) {
            System.err.println("[voice] settings not saved: " + e.getMessage());
        }
    }

    private static float number(Properties p, String key, float fallback, float min, float max) {
        try {
            return clamp(Float.parseFloat(p.getProperty(key, String.valueOf(fallback))), min, max);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean flag(Properties p, String key, boolean fallback) {
        return Boolean.parseBoolean(p.getProperty(key, String.valueOf(fallback)));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
