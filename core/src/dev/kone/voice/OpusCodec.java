package dev.kone.voice;

import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusEncoder;
import io.github.jaredmdobson.concentus.OpusException;

import java.util.Arrays;

/** Opus at 24 kbit/s, under the server's default limit of 32. */
public final class OpusCodec implements Codec {

    private OpusEncoder encoder;
    private OpusDecoder decoder;

    public byte[] encode(short[] pcm) {
        try {
            if (encoder == null) {
                encoder = new OpusEncoder(48000, 1, OpusApplication.OPUS_APPLICATION_VOIP);
                encoder.setBitrate(24000);
            }
            byte[] out = new byte[400];
            return Arrays.copyOf(out, encoder.encode(pcm, 0, SAMPLES, out, 0, out.length));
        } catch (OpusException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A frame that cannot be decoded plays as silence: it came from another client. */
    public short[] decode(byte[] frame) {
        short[] pcm = new short[SAMPLES];
        try {
            if (decoder == null) {
                decoder = new OpusDecoder(48000, 1);
            }
            decoder.decode(frame, 0, frame.length, pcm, 0, SAMPLES, false);
        } catch (Exception e) {
            Arrays.fill(pcm, (short) 0);
        }
        return pcm;
    }
}
