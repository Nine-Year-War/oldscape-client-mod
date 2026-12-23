import org.junit.jupiter.api.Test;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Receiver;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Synthesizer;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("resource") // the receivers here are in-memory fakes
class AudioPlayerTest {

    @Test
    void gainFollowsDecibels() {
        assertEquals(1.0, AudioPlayer.gain(0), 1e-9);
        assertEquals(0.631, AudioPlayer.gain(-400), 1e-3);
        assertEquals(0.251, AudioPlayer.gain(-1200), 1e-3);
        assertEquals(1.0, AudioPlayer.gain(500), 1e-9, "never louder than full volume");
    }

    @Test
    void fullVolumeLeavesSamplesAlone() {
        byte[] wav = wav(0, 255, 128, 64);

        assertArrayEquals(wav, AudioPlayer.scaleUnsigned8BitWav(wav, 1.0));
    }

    @Test
    void scalingMovesSamplesTowardsSilenceAndKeepsTheHeader() {
        byte[] wav = wav(0, 255, 128, 64);
        byte[] half = AudioPlayer.scaleUnsigned8BitWav(wav, 0.5);

        assertArrayEquals(java.util.Arrays.copyOf(wav, 44), java.util.Arrays.copyOf(half, 44));
        assertEquals(64, half[44] & 0xff);   // -128 -> -64
        assertEquals(192, half[45] & 0xff);  // +127 -> +64 (rounded)
        assertEquals(128, half[46] & 0xff);  // silence stays silence
        assertEquals(96, half[47] & 0xff);   // -64 -> -32
    }

    @Test
    void scalingDoesNotChangeTheInput() {
        byte[] wav = wav(0, 255);
        AudioPlayer.scaleUnsigned8BitWav(wav, 0.25);

        assertEquals(0, wav[44] & 0xff);
    }

    @Test
    void songChannelVolumesAreScaled() throws InvalidMidiDataException {
        RecordingReceiver synth = new RecordingReceiver();
        AudioPlayer.MidiVolumeReceiver output = new AudioPlayer.MidiVolumeReceiver(synth);
        output.setGain(0.5);
        synth.messages.clear();

        output.send(new ShortMessage(ShortMessage.CONTROL_CHANGE, 3, 7, 120), 0);

        assertEquals(List.of("cc ch3 #7=60"), synth.describe());
    }

    @Test
    void changingTheGainRescalesEveryChannelFromTheSongsLevels() throws InvalidMidiDataException {
        RecordingReceiver synth = new RecordingReceiver();
        AudioPlayer.MidiVolumeReceiver output = new AudioPlayer.MidiVolumeReceiver(synth);
        output.send(new ShortMessage(ShortMessage.CONTROL_CHANGE, 0, 7, 80), 0);
        synth.messages.clear();

        output.setGain(0.25);

        List<String> sent = synth.describe();
        assertEquals(16, sent.size());
        assertEquals("cc ch0 #7=20", sent.get(0));
        assertEquals("cc ch1 #7=25", sent.get(1), "untouched channels use the General MIDI default, 100");
    }

    @Test
    void otherMessagesPassThroughUnchanged() throws InvalidMidiDataException {
        RecordingReceiver synth = new RecordingReceiver();
        AudioPlayer.MidiVolumeReceiver output = new AudioPlayer.MidiVolumeReceiver(synth);
        ShortMessage noteOn = new ShortMessage(ShortMessage.NOTE_ON, 2, 60, 100);

        output.send(noteOn, 1234);

        assertSame(noteOn, synth.messages.getFirst());
    }

    @Test
    void silenceTurnsOffEveryChannel() {
        RecordingReceiver synth = new RecordingReceiver();
        AudioPlayer.MidiVolumeReceiver output = new AudioPlayer.MidiVolumeReceiver(synth);

        output.silence();

        List<String> sent = synth.describe();
        assertEquals(32, sent.size());
        assertTrue(sent.contains("cc ch15 #123=0"));
        assertTrue(sent.contains("cc ch15 #120=0"));
    }

    @Test
    void rmidIsUnwrappedToTheMidiInside() {
        byte[] smf = "MThd-fake-midi-body".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        byte[] rmid = riff("RMID", chunk("LIST", new byte[3]), chunk("data", smf));

        assertArrayEquals(smf, AudioPlayer.unwrapRmid(rmid));
    }

    @Test
    void plainMidiIsLeftAlone() {
        byte[] smf = "MThd-plain".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);

        assertSame(smf, AudioPlayer.unwrapRmid(smf));
    }

    @Test
    void truncatedRmidIsLeftAloneRatherThanThrowing() {
        byte[] rmid = riff("RMID", chunk("data", new byte[10]));
        byte[] truncated = java.util.Arrays.copyOf(rmid, rmid.length - 4);

        assertSame(truncated, AudioPlayer.unwrapRmid(truncated));
    }

    /**
     * The device can be busy for a moment, with another program's sound for example.
     */
    @Test
    void soundsComeBackAfterTheDeviceWasBusy() {
        Computer computer = new Computer();
        AudioPlayer player = new AudioPlayer(computer, () -> computer.time);
        computer.problem = new LineUnavailableException("busy");
        player.startClip(SOUND);
        player.startClip(SOUND);
        assertEquals(1, computer.tries, "tried once, not for every sound");

        computer.problem = null;
        computer.time += 9_000_000_000L;
        player.startClip(SOUND);
        assertEquals(0, computer.played);

        computer.time += 1_000_000_000L;
        player.startClip(SOUND);
        player.startClip(SOUND);
        assertEquals(2, computer.played);
    }

    @Test
    void aSoundThatTheDeviceCannotPlayIsSkipped() {
        Computer computer = new Computer();
        AudioPlayer player = new AudioPlayer(computer, () -> computer.time);
        computer.problem = new IllegalArgumentException("Invalid format");
        player.startClip(SOUND);
        assertEquals(1, computer.closed, "nothing is left open");

        computer.problem = null;
        player.startClip(SOUND);
        assertEquals(1, computer.played);
    }

    @Test
    void musicIsTriedAgainToo() {
        Computer computer = new Computer();
        AudioPlayer player = new AudioPlayer(computer, () -> computer.time);
        player.startSong(new byte[0], true);
        player.startSong(new byte[0], true);
        assertEquals(1, computer.synthesizers);

        computer.time += 10_000_000_000L;
        player.startSong(new byte[0], true);
        assertEquals(2, computer.synthesizers);
    }

    /**
     * A quarter of a second of silence.
     */
    private static final byte[] SOUND = silence();

    private static byte[] silence() {
        SoundTrack.waveBuffer.position = 0;
        byte[] wave = new SoundTrack() {
            @Override
            public int generate(int loopCount) {
                java.util.Arrays.fill(waveBytes, 44, 44 + 5512, (byte) -128);
                return 5512;
            }
        }.getWave(1).data;
        return java.util.Arrays.copyOf(wave, 44 + 5512);
    }

    /**
     * A computer without a synthesizer, and with a sound device that may have a problem.
     */
    private static final class Computer implements AudioPlayer.Devices {

        private long time = 1;
        private Exception problem;
        private int tries;
        private int played;
        private int closed;
        private int synthesizers;

        @Override
        public Clip clip() {
            tries++;
            return (Clip) Proxy.newProxyInstance(Clip.class.getClassLoader(), new Class<?>[]{Clip.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "open" -> {
                        if (problem != null) {
                            throw problem;
                        }
                    }
                    case "start" -> played++;
                    case "close" -> closed++;
                }
                return null;
            });
        }

        @Override
        public Synthesizer synthesizer() throws MidiUnavailableException {
            synthesizers++;
            throw new MidiUnavailableException("none");
        }

    }

    private static byte[] riff(String form, byte[]... chunks) {
        java.io.ByteArrayOutputStream body = new java.io.ByteArrayOutputStream();
        body.writeBytes(form.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
        for (byte[] c : chunks) {
            body.writeBytes(c);
        }
        return chunk("RIFF", body.toByteArray());
    }

    private static byte[] chunk(String id, byte[] data) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        out.writeBytes(id.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
        int n = data.length;
        out.write(n);
        out.write(n >> 8);
        out.write(n >> 16);
        out.write(n >> 24);
        out.writeBytes(data);
        if ((n & 1) != 0) {
            out.write(0);
        }
        return out.toByteArray();
    }

    private static byte[] wav(int... samples) {
        byte[] wav = new byte[44 + samples.length];
        for (int i = 0; i < 44; i++) {
            wav[i] = (byte) (i + 1); // recognisable header bytes
        }
        for (int i = 0; i < samples.length; i++) {
            wav[44 + i] = (byte) samples[i];
        }
        return wav;
    }

    private static final class RecordingReceiver implements Receiver {

        final List<MidiMessage> messages = new ArrayList<>();

        @Override
        public void send(MidiMessage message, long timeStamp) {
            messages.add(message);
        }

        @Override
        public void close() {
        }

        List<String> describe() {
            return messages.stream()
                .map(m -> (ShortMessage) m)
                .map(m -> "cc ch" + m.getChannel() + " #" + m.getData1() + "=" + m.getData2())
                .toList();
        }

    }

}
