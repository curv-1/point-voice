import dev.kone.voice.*;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.*;

/** Run: javac --release 8 -cp concentus.jar -d out core/src/dev/kone/voice/*.java core/test/Check.java && java -cp "out;concentus.jar" Check */
public class Check {
    static void is(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    static final class Raw implements Codec {
        public byte[] encode(short[] pcm) { return new byte[]{(byte) pcm[0]}; }
        public short[] decode(byte[] f) { short[] p = new short[SAMPLES]; Arrays.fill(p, (short) (f[0] * 300)); return p; }
    }

    static byte[] relayed(UUID who, int seq, int value, int volume) {
        return ByteBuffer.allocate(22).put((byte) 2).putLong(who.getMostSignificantBits())
                .putLong(who.getLeastSignificantBits()).put((byte) 0).put((byte) volume)
                .putShort((short) seq).put((byte) value).array();
    }

    static short[] tone(int amplitude) {
        short[] pcm = new short[Codec.SAMPLES];
        for (int i = 0; i < pcm.length; i++) pcm[i] = (short) (amplitude * Math.sin(2 * Math.PI * 440 * i / 48000));
        return pcm;
    }

    public static void main(String[] args) throws Exception {
        final List<byte[]> sent = new ArrayList<byte[]>();
        File file = File.createTempFile("voice", ".properties");
        Settings settings = new Settings(file);
        VoiceClient client = new VoiceClient(sent::add, Raw::new, settings);
        short[] mic = new short[Codec.SAMPLES];
        mic[0] = 7;
        client.talk(mic, false);
        client.join();
        is(sent.size() == 1 && Arrays.equals(sent.get(0), new byte[]{1, 2}), "hello, silent before welcome");
        client.receive(new byte[]{1, 2, 32});
        client.talk(mic, false);
        client.talk(mic, true);
        is(Arrays.equals(sent.get(2), new byte[]{2, 1, 0, 1, 7}), "whisper packet with sequence");
        settings.muted = true;
        client.talk(mic, false);
        settings.muted = false;
        is(sent.size() == 3, "muted sends nothing");

        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        client.receive(relayed(a, 1, 10, 255));
        client.receive(relayed(a, 2, 10, 255));
        client.receive(relayed(b, 1, 20, 51));
        client.receive(relayed(b, 2, 20, 51));
        is(client.mix()[0] == 3000 + 1200, "distance volume applied: ");
        is(client.speaking().size() == 2, "both listed");
        settings.setVolume(a, 0);
        is(client.mix()[0] == 1200, "one player muted");
        settings.setVolume(a, 1);
        settings.deafened = true;
        client.receive(relayed(a, 3, 10, 255));
        client.receive(relayed(a, 4, 10, 255));
        is(client.mix() == null, "deafened hears nothing");
        settings.deafened = false;

        for (int i = 0; i < 50; i++) client.receive(relayed(a, 100 + i, 1, 255));
        int played = 0;
        while (client.mix() != null) played++;
        is(played <= 10 && played >= 8, "a burst is cut to 200 ms: " + played);

        client.receive(new byte[]{3, 1, 'x', 1, 1, 'x', 1, 2});
        is(client.group().equals("x") && client.groups().get(0).locked && client.groups().get(0).members == 2, "group list");
        client.receive(new byte[]{4, 1});
        is(client.notice() == 1, "notice");
        client.joinGroup("ab", "c");
        is(Arrays.equals(sent.get(sent.size() - 1), new byte[]{3, 2, 'a', 'b', 1, 'c'}), "join packet");

        int before = sent.size();
        client.setTesting(true);
        client.talk(mic, false);
        is(sent.size() == before && client.mix()[0] == 7, "mic test loops back, sends nothing");
        client.setTesting(false);

        MicProcessor processor = new MicProcessor();
        settings.noiseSuppression = false;
        is(processor.process(tone(8000), settings), "speech level activates");
        for (int i = 0; i < 20; i++) processor.process(new short[Codec.SAMPLES], settings);
        is(!processor.process(new short[Codec.SAMPLES], settings), "silence closes after the hangover");
        settings.micGain = 2;
        short[] loud = tone(30000);
        processor.process(loud, settings);
        int peak = 0;
        for (short s : loud) peak = Math.max(peak, s);
        is(peak == Short.MAX_VALUE, "gain clips, not wraps");
        settings.micGain = 1;
        settings.noiseSuppression = true;
        MicProcessor gate = new MicProcessor();
        short[] noise = null;
        for (int i = 0; i < 100; i++) { noise = tone(300); gate.process(noise, settings); }
        long quiet = 0;
        for (short s : noise) quiet = Math.max(quiet, Math.abs(s));
        is(quiet < 80, "steady noise gated: " + quiet);
        short[] speech = tone(8000);
        gate.process(speech, settings);
        is(speech[900] != 0 && gate.process(tone(8000), settings), "speech passes the gate");

        settings.threshold = 0.6f;
        settings.setVolume(a, 0.5f);
        settings.save();
        Settings again = new Settings(file);
        is(again.threshold == 0.6f && again.volumeOf(a) == 0.5f, "settings kept");
        file.delete();

        OpusCodec opus = new OpusCodec();
        is(opus.encode(tone(8000)).length <= 400 && opus.decode(new byte[]{1, 2, 3}).length == 960, "opus");
        System.out.println("voice client ok");
    }
}
