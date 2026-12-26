package dev.kone.voice;

/** Encodes and decodes 20 ms mono frames at 48 kHz. Stateful: one per direction and speaker. */
public interface Codec {
    int SAMPLES = 960;

    byte[] encode(short[] pcm);

    short[] decode(byte[] frame);

    interface Factory {
        Codec create();
    }
}
