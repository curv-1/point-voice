package dev.kone.voice;

/**
 * What happens to a captured frame before it is sent: noise suppression (a high pass against hum
 * and a gate against steady background noise), gain, a level for the meter and voice detection.
 */
public final class MicProcessor {

    /** Frames voice activation stays open after the last loud one, so word endings are not cut. */
    private static final int HANGOVER = 15;

    private float lastIn, lastOut;
    private float floor = 100;
    private float gate = 1;
    private int open;
    private volatile float level;

    /** Changes the frame in place. Returns whether it is loud enough for voice activation. */
    public boolean process(short[] pcm, Settings settings) {
        long energy = 0;
        for (int i = 0; i < pcm.length; i++) {
            float sample = pcm[i];
            if (settings.noiseSuppression) {
                // First order high pass at about 100 Hz.
                float out = 0.987f * (lastOut + sample - lastIn);
                lastIn = sample;
                lastOut = out;
                sample = out;
            }
            pcm[i] = clip(sample);
            energy += (long) pcm[i] * pcm[i];
        }
        float rms = (float) Math.sqrt(energy / (double) pcm.length);
        float target = 1;
        if (settings.noiseSuppression) {
            // The floor follows quiet stretches down at once and creeps up, tracking the room.
            floor = rms < floor ? rms : Math.min(rms, floor * 1.002f + 0.05f);
            target = rms > floor * 3 + 60 ? 1 : 0.1f;
        }
        float from = gate;
        gate = target > gate ? target : gate * 0.8f + target * 0.2f;
        for (int i = 0; i < pcm.length; i++) {
            float step = from + (gate - from) * i / pcm.length;
            pcm[i] = clip(pcm[i] * step * settings.micGain);
        }
        // Decibels from -60 to 0 as 0 to 1, after gain so the meter shows what is sent.
        double sent = rms * gate * settings.micGain / 32768;
        level = sent <= 0 ? 0 : (float) Math.max(0, Math.min(1, 1 + 20 * Math.log10(sent) / 60));
        if (level >= settings.threshold) {
            open = HANGOVER;
        } else if (open > 0) {
            open--;
        }
        return open > 0;
    }

    public float level() {
        return level;
    }

    private static short clip(float value) {
        return (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, value));
    }
}
