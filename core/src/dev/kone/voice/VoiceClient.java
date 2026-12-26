package dev.kone.voice;

import java.io.UnsupportedEncodingException;
import java.nio.ByteBuffer;
import java.util.*;

/**
 * The client's half of PROTOCOL.md, free of Minecraft and of sound devices, so every mod version
 * shares it. The mod passes channel bytes in and out; the audio threads talk and mix.
 */
public final class VoiceClient {

    public static final String CHANNEL = "PointVoice";
    private static final int VERSION = 2;
    private static final int HELLO = 1, AUDIO = 2, JOIN = 3, LEAVE = 4;
    private static final int WELCOME = 1, GROUPS = 3, NOTICE = 4, PLAYER = 5;
    /** Frames held before a speaker starts, so a little jitter does not leave gaps. */
    private static final int START = 2;
    /** At most 200 ms queued: what arrives in a burst after a stall is mostly skipped. */
    private static final int LIMIT = 10;
    private static final long IDLE_MILLIS = 10_000;

    public interface Transport {
        void send(byte[] data);
    }

    public static final class Group {
        public final String name;
        public final boolean locked;
        public final int members;

        private Group(String name, boolean locked, int members) {
            this.name = name;
            this.locked = locked;
            this.members = members;
        }
    }

    private static final class Frame {
        private final byte[] opus;
        private final float volume;

        private Frame(byte[] opus, float volume) {
            this.opus = opus;
            this.volume = volume;
        }
    }

    private static final class Stream {
        private final Codec codec;
        private final Deque<Frame> frames = new ArrayDeque<Frame>();
        private int last = -1;
        private boolean playing;
        private boolean whispering;
        private long heard;

        private Stream(Codec codec) {
            this.codec = codec;
        }
    }

    private final Transport transport;
    private final Codec.Factory codecs;
    private final Settings settings;
    private final Map<UUID, Stream> streams = new HashMap<UUID, Stream>();
    /** The microphone test: processed frames played straight back, never sent. */
    private final Deque<short[]> loopback = new ArrayDeque<short[]>();
    private Codec encoder;
    private boolean welcomed;
    private int sequence;
    private volatile boolean testing;
    private List<Group> groups = Collections.emptyList();
    private String group = "";
    private int notice;
    /** Other voice users, as the server names them. */
    private final Map<UUID, String> players = new LinkedHashMap<UUID, String>();

    public VoiceClient(Transport transport, Codec.Factory codecs, Settings settings) {
        this.transport = transport;
        this.codecs = codecs;
        this.settings = settings;
    }

    /** After joining a server. A server without voice never answers, and nothing more is sent. */
    public synchronized void join() {
        leave();
        transport.send(new byte[]{HELLO, VERSION});
    }

    public synchronized void leave() {
        welcomed = false;
        sequence = 0;
        streams.clear();
        encoder = null;
        groups = Collections.emptyList();
        group = "";
        notice = 0;
        players.clear();
    }

    public synchronized boolean isWelcomed() {
        return welcomed;
    }

    public synchronized void receive(byte[] data) {
        if (data.length == 3 && data[0] == WELCOME && !welcomed) {
            welcomed = data[1] == VERSION;
            return;
        }
        if (!welcomed || data.length < 2) {
            return;
        }
        if (data[0] == AUDIO) {
            receiveAudio(data);
        } else if (data[0] == GROUPS) {
            receiveGroups(data);
        } else if (data[0] == PLAYER) {
            receivePlayer(data);
        } else if (data[0] == NOTICE) {
            notice = data[1];
        }
    }

    private void receiveAudio(byte[] data) {
        if (data.length <= 21) {
            return;
        }
        ByteBuffer in = ByteBuffer.wrap(data, 1, data.length - 1);
        UUID speaker = new UUID(in.getLong(), in.getLong());
        boolean whisper = (in.get() & 1) != 0;
        float volume = (in.get() & 0xFF) / 255f;
        int number = in.getShort() & 0xFFFF;
        byte[] opus = new byte[in.remaining()];
        in.get(opus);

        Stream stream = streams.get(speaker);
        long now = System.currentTimeMillis();
        // After a pause the speaker may have rejoined and begun again from zero.
        if (stream == null || now - stream.heard > 1000 && stream.frames.isEmpty()) {
            stream = new Stream(codecs.create());
            streams.put(speaker, stream);
        }
        // The counter wraps, so "newer" is judged by the signed 16 bit distance.
        if (stream.last >= 0 && (short) (number - stream.last) <= 0) {
            return;
        }
        stream.last = number;
        stream.heard = now;
        stream.whispering = whisper;
        stream.frames.add(new Frame(opus, volume));
        while (stream.frames.size() > LIMIT) {
            stream.frames.poll();
        }
    }

    private void receiveGroups(byte[] data) {
        try {
            ByteBuffer in = ByteBuffer.wrap(data, 1, data.length - 1);
            String own = text(in);
            List<Group> list = new ArrayList<Group>();
            for (int left = in.get() & 0xFF; left > 0; left--) {
                list.add(new Group(text(in), in.get() != 0, in.get() & 0xFF));
            }
            group = own;
            groups = list;
            notice = 0;
        } catch (RuntimeException e) {
            System.err.println("[voice] unreadable group list");
        }
    }

    private void receivePlayer(byte[] data) {
        try {
            ByteBuffer in = ByteBuffer.wrap(data, 2, data.length - 2);
            UUID id = new UUID(in.getLong(), in.getLong());
            if (data[1] == 0) {
                players.remove(id);
            } else {
                players.put(id, text(in));
            }
        } catch (RuntimeException e) {
            System.err.println("[voice] unreadable player entry");
        }
    }

    public synchronized Map<UUID, String> players() {
        return new LinkedHashMap<UUID, String>(players);
    }

    private static String text(ByteBuffer in) {
        byte[] bytes = new byte[in.get() & 0xFF];
        in.get(bytes);
        return utf8(bytes);
    }

    private static String utf8(byte[] bytes) {
        try {
            return new String(bytes, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    private static byte[] utf8(String text) {
        try {
            byte[] bytes = text.getBytes("UTF-8");
            return bytes.length > 255 ? Arrays.copyOf(bytes, 255) : bytes;
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    public synchronized void joinGroup(String name, String password) {
        if (welcomed) {
            notice = 0;
            byte[] n = utf8(name), p = utf8(password);
            transport.send(ByteBuffer.allocate(3 + n.length + p.length).put((byte) JOIN)
                    .put((byte) n.length).put(n).put((byte) p.length).put(p).array());
        }
    }

    public synchronized void leaveGroup() {
        if (welcomed) {
            transport.send(new byte[]{LEAVE});
        }
    }

    public synchronized List<Group> groups() {
        return groups;
    }

    /** The joined group's name, empty for none. */
    public synchronized String group() {
        return group;
    }

    /** Why the last group request was refused, 0 for no refusal. */
    public synchronized int notice() {
        return notice;
    }

    public synchronized void setTesting(boolean testing) {
        this.testing = testing;
        loopback.clear();
    }

    public boolean isTesting() {
        return testing;
    }

    /** One processed frame that should be heard: by others, or only by oneself while testing. */
    public synchronized void talk(short[] pcm, boolean whisper) {
        if (testing) {
            loopback.add(pcm.clone());
            while (loopback.size() > LIMIT) {
                loopback.poll();
            }
            return;
        }
        if (!welcomed || settings.muted || settings.deafened) {
            return;
        }
        if (encoder == null) {
            encoder = codecs.create();
        }
        byte[] opus = encoder.encode(pcm);
        transport.send(ByteBuffer.allocate(4 + opus.length).put((byte) AUDIO)
                .put((byte) (whisper ? 1 : 0)).putShort((short) sequence++).put(opus).array());
    }

    /** The next 20 ms of everything to be heard, added together; null when there is nothing. */
    public synchronized short[] mix() {
        float[] sum = null;
        long now = System.currentTimeMillis();
        short[] own = loopback.poll();
        if (own != null) {
            sum = add(sum, own, settings.volume);
        }
        for (Iterator<Map.Entry<UUID, Stream>> it = streams.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Stream> entry = it.next();
            Stream stream = entry.getValue();
            // A short remark may never fill the start buffer; play it once it stops growing.
            if (!stream.playing) {
                stream.playing = stream.frames.size() >= START
                        || !stream.frames.isEmpty() && now - stream.heard > 60;
            }
            Frame frame = stream.playing ? stream.frames.poll() : null;
            if (frame == null) {
                stream.playing = false;
                if (now - stream.heard > IDLE_MILLIS) {
                    it.remove();
                }
                continue;
            }
            float volume = settings.deafened ? 0 : frame.volume * settings.volumeOf(entry.getKey()) * settings.volume;
            // Decoded even when silent, to keep the decoder's state in step.
            short[] pcm = stream.codec.decode(frame.opus);
            if (volume > 0) {
                sum = add(sum, pcm, volume);
            }
        }
        if (sum == null) {
            return null;
        }
        short[] out = new short[sum.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, sum[i]));
        }
        return out;
    }

    private static float[] add(float[] sum, short[] pcm, float volume) {
        if (sum == null) {
            sum = new float[Codec.SAMPLES];
        }
        for (int i = 0; i < sum.length && i < pcm.length; i++) {
            sum[i] += pcm[i] * volume;
        }
        return sum;
    }

    /** Who is being played right now, with whether they are whispering. */
    public synchronized Map<UUID, Boolean> speaking() {
        Map<UUID, Boolean> speaking = new HashMap<UUID, Boolean>();
        for (Map.Entry<UUID, Stream> entry : streams.entrySet()) {
            if (entry.getValue().playing) {
                speaking.put(entry.getKey(), entry.getValue().whispering);
            }
        }
        return speaking;
    }
}
