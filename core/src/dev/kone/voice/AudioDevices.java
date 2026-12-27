package dev.kone.voice;

import java.util.ArrayList;
import java.util.List;
import javax.sound.sampled.*;

/** The chosen microphone and speakers, each on its own thread. A missing device just stays quiet. */
public final class AudioDevices {

    private static final AudioFormat FORMAT = new AudioFormat(48000, 16, 1, true, false);
    private static final int BYTES = Codec.SAMPLES * 2;

    private final VoiceClient client;
    private final Settings settings;
    private final MicProcessor processor = new MicProcessor();
    private volatile boolean talkKey;
    private volatile boolean whisperKey;
    private volatile boolean transmitting;
    private volatile String microphoneError;
    private volatile boolean running = true;

    public AudioDevices(VoiceClient client, Settings settings) {
        this.client = client;
        this.settings = settings;
        start("voice-microphone", new Runnable() {
            public void run() {
                capture();
            }
        });
        start("voice-speakers", new Runnable() {
            public void run() {
                play();
            }
        });
    }

    public void setKeys(boolean talk, boolean whisper) {
        this.talkKey = talk;
        this.whisperKey = whisper;
    }

    /** Whether your voice is going out right now. */
    public boolean isTransmitting() {
        return transmitting;
    }

    /** The microphone's level, 0 to 1. */
    public float level() {
        return processor.level();
    }

    public String microphoneError() {
        return microphoneError;
    }

    public void close() {
        running = false;
    }

    /** The names of the devices that can record, or play, in this format. */
    public static List<String> devices(boolean input) {
        List<String> names = new ArrayList<String>();
        DataLine.Info wanted = new DataLine.Info(input ? TargetDataLine.class : SourceDataLine.class, FORMAT);
        for (Mixer.Info info : AudioSystem.getMixerInfo()) {
            if (AudioSystem.getMixer(info).isLineSupported(wanted)) {
                names.add(info.getName());
            }
        }
        return names;
    }

    /** The named device's line, or the system default when the name is empty or gone. */
    private static DataLine line(boolean input, String name) throws LineUnavailableException {
        DataLine.Info wanted = new DataLine.Info(input ? TargetDataLine.class : SourceDataLine.class, FORMAT);
        for (Mixer.Info info : AudioSystem.getMixerInfo()) {
            if (info.getName().equals(name) && AudioSystem.getMixer(info).isLineSupported(wanted)) {
                return (DataLine) AudioSystem.getMixer(info).getLine(wanted);
            }
        }
        return input ? AudioSystem.getTargetDataLine(FORMAT) : AudioSystem.getSourceDataLine(FORMAT);
    }

    private static void start(String name, Runnable task) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    private void capture() {
        TargetDataLine line = null;
        String opened = null;
        byte[] bytes = new byte[BYTES];
        short[] pcm = new short[Codec.SAMPLES];
        while (running) {
            try {
                boolean wanted = client.isTesting()
                        || client.isWelcomed() && !settings.muted && !settings.deafened;
                String device = settings.microphone;
                if (line != null && (!wanted || !device.equals(opened))) {
                    line.close();
                    line = null;
                }
                if (!wanted) {
                    transmitting = false;
                    Thread.sleep(20);
                    continue;
                }
                if (line == null) {
                    line = (TargetDataLine) line(true, device);
                    line.open(FORMAT, BYTES * 4);
                    line.start();
                    opened = device;
                    microphoneError = null;
                }
                if (line.read(bytes, 0, BYTES) != BYTES) {
                    Thread.sleep(5);
                    continue;
                }
                for (int i = 0; i < pcm.length; i++) {
                    pcm[i] = (short) (bytes[i * 2] & 0xFF | bytes[i * 2 + 1] << 8);
                }
                boolean loud = processor.process(pcm, settings);
                boolean send = client.isTesting() || talkKey || whisperKey || settings.voiceActivation && loud;
                if (send) {
                    client.talk(pcm, whisperKey);
                }
                transmitting = send && !client.isTesting();
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                microphoneError = String.valueOf(e.getMessage());
                transmitting = false;
                if (line != null) {
                    line.close();
                    line = null;
                }
                sleep(2000);
            }
        }
        if (line != null) {
            line.close();
        }
    }

    private void play() {
        SourceDataLine line = null;
        String opened = null;
        byte[] bytes = new byte[BYTES];
        while (running) {
            try {
                String device = settings.speakers;
                if (line != null && !device.equals(opened)) {
                    line.close();
                    line = null;
                }
                short[] pcm = client.mix();
                if (pcm == null) {
                    if (line == null) {
                        Thread.sleep(10);
                        continue;
                    }
                    // An open line that runs dry replays its last samples, so feed it silence.
                    pcm = new short[Codec.SAMPLES];
                }
                if (line == null) {
                    line = (SourceDataLine) line(false, device);
                    line.open(FORMAT, BYTES * 4);
                    line.start();
                    opened = device;
                }
                for (int i = 0; i < pcm.length; i++) {
                    bytes[i * 2] = (byte) pcm[i];
                    bytes[i * 2 + 1] = (byte) (pcm[i] >> 8);
                }
                line.write(bytes, 0, BYTES); // blocks, which paces the mixing
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                System.err.println("[voice] speakers: " + e.getMessage());
                if (line != null) {
                    line.close();
                    line = null;
                }
                sleep(2000);
            }
        }
        if (line != null) {
            line.close();
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
