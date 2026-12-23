import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Receiver;
import javax.sound.midi.Sequencer;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Synthesizer;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Plays the game's sound effects (WAV files made by {@link SoundTrack}) and music (MIDI files from
 * the cache) with {@code javax.sound}.
 *
 * <p>All methods return immediately: device work runs in order on two background threads, one for
 * sound effects and one for music, since opening audio lines and the MIDI synthesizer can take a
 * noticeable time, and a song fading out must not hold up sound effects. While a device does not
 * work, that is logged once and it is tried again every ten seconds at most (see {@link Outage}).
 *
 * <p>Volumes are in hundredths of a decibel, as the game's settings use them: 0 is full volume,
 * -400 is 4 dB quieter, and so on.
 */
public final class AudioPlayer {

    /**
     * WAV files larger than this are not played (the limit the original client used).
     */
    static final int MAX_SOUND_BYTES = 2_000_000;
    /**
     * How long a song fades out before the next one starts.
     */
    static final long FADE_MILLIS = 1_000;
    private static final int WAV_HEADER_BYTES = 44;

    private final ExecutorService soundWorker = Executors.newSingleThreadExecutor(
        Thread.ofPlatform().name("audio-sound").daemon().factory());
    private final ExecutorService musicWorker = Executors.newSingleThreadExecutor(
        Thread.ofPlatform().name("audio-music").daemon().factory());

    /**
     * Where the sound comes out. Tests bring their own.
     */
    interface Devices {

        default Clip clip() throws LineUnavailableException {
            return AudioSystem.getClip();
        }

        default Synthesizer synthesizer() throws MidiUnavailableException {
            return MidiSystem.getSynthesizer();
        }

    }

    /**
     * Whether a device works. It can be busy for a moment, or not be there at all; then not every sound
     * needs to try it, and the log does not need to hear about it every time.
     */
    private static final class Outage {

        private static final long RETRY_NANOS = 10_000_000_000L;

        private final LongSupplier clock;
        private boolean failing;
        private long failedAt;

        private Outage(LongSupplier clock) {
            this.clock = clock;
        }

        boolean isOver() {
            return !failing || ((clock.getAsLong() - failedAt) >= RETRY_NANOS);
        }

        void fail(String message, Exception cause) {
            if (!failing) {
                Log.warn(message, cause);
            }
            failing = true;
            failedAt = clock.getAsLong();
        }

        void works() {
            failing = false;
        }

    }

    private final Devices devices;

    // Touched only on the sound worker.
    private final Outage soundOutage;
    private byte[] lastSound;
    private int soundVolume;

    // Touched only on the music worker.
    private final Outage musicOutage;
    private Sequencer sequencer;
    private Synthesizer synthesizer;
    private MidiVolumeReceiver musicOutput;
    private int musicVolume;

    public AudioPlayer() {
        this(new Devices() {
        }, System::nanoTime);
    }

    AudioPlayer(Devices devices, LongSupplier clock) {
        this.devices = devices;
        soundOutage = new Outage(clock);
        musicOutage = new Outage(clock);
    }

    /**
     * Plays a WAV file. The bytes are copied, so the caller may reuse its buffer straight away.
     *
     * @return false if the sound is too big to play (the caller may try again later).
     */
    public boolean playSound(byte[] wav, int length) {
        if (length > MAX_SOUND_BYTES) {
            return false;
        }
        byte[] copy = Arrays.copyOf(wav, length);
        submit(soundWorker, () -> {
            lastSound = copy;
            startClip(copy);
        });
        return true;
    }

    /**
     * Plays the last sound again.
     */
    public boolean replaySound() {
        submit(soundWorker, () -> {
            if (lastSound != null) {
                startClip(lastSound);
            }
        });
        return true;
    }

    public void setSoundVolume(int centibels) {
        submit(soundWorker, () -> soundVolume = centibels);
    }

    /**
     * Plays a MIDI song, replacing the current one.
     *
     * @param fade true for area music: the current song fades out first and the new one loops.
     *             false for a jingle: it starts straight away and plays once.
     */
    public void playSong(byte[] midi, boolean fade) {
        byte[] copy = midi.clone();
        submit(musicWorker, () -> startSong(copy, fade));
    }

    public void stopSong() {
        submit(musicWorker, this::stopSequencer);
    }

    public void setMusicVolume(int centibels) {
        submit(musicWorker, () -> {
            musicVolume = centibels;
            if (musicOutput != null) {
                musicOutput.setGain(gain(centibels));
            }
        });
    }

    /**
     * Stops all audio and releases the devices.
     */
    public void close() {
        submit(musicWorker, () -> {
            stopSequencer();
            if (sequencer != null) {
                sequencer.close();
            }
            if (synthesizer != null) {
                synthesizer.close();
            }
        });
        soundWorker.shutdown();
        musicWorker.shutdown();
        try {
            musicWorker.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void submit(ExecutorService worker, Runnable task) {
        try {
            worker.execute(() -> {
                try {
                    task.run();
                } catch (RuntimeException e) {
                    Log.warn("Audio task failed", e);
                }
            });
        } catch (RejectedExecutionException ignored) {
            // Closed: the client is shutting down.
        }
    }

    // ---- sound effects -------------------------------------------------------------------------

    void startClip(byte[] wav) {
        if (!soundOutage.isOver()) {
            return;
        }
        Clip clip;
        try {
            clip = devices.clip();
        } catch (LineUnavailableException | IllegalArgumentException | SecurityException e) {
            soundOutage.fail("No audio output available; no sound effects for now", e);
            return;
        }
        byte[] scaled = scaleUnsigned8BitWav(wav, gain(soundVolume));
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(scaled))) {
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    event.getLine().close();
                }
            });
            clip.open(stream);
            clip.start();
            soundOutage.works();
        } catch (LineUnavailableException | SecurityException e) {
            clip.close();
            soundOutage.fail("The audio output is not available; no sound effects for now", e);
        } catch (UnsupportedAudioFileException | IOException | IllegalArgumentException e) {
            clip.close();
            Log.warnOnce("Could not play a sound effect: " + e);
        }
    }

    /**
     * Returns an 8-bit unsigned PCM WAV file with its samples scaled by {@code gain}: a scaled copy,
     * or {@code wav} itself at full volume (it is never modified).
     */
    static byte[] scaleUnsigned8BitWav(byte[] wav, double gain) {
        if (gain >= 1.0) {
            return wav;
        }
        byte[] out = wav.clone();
        for (int i = WAV_HEADER_BYTES; i < out.length; i++) {
            int sample = (out[i] & 0xff) - 128;
            out[i] = (byte) ((int) Math.round(sample * gain) + 128);
        }
        return out;
    }

    // ---- music ---------------------------------------------------------------------------------

    void startSong(byte[] midi, boolean fade) {
        if (!openMusic()) {
            return;
        }
        if (fade && sequencer.isRunning()) {
            fadeOut();
        }
        stopSequencer();
        try {
            sequencer.setSequence(MidiSystem.getSequence(new ByteArrayInputStream(unwrapRmid(midi))));
        } catch (InvalidMidiDataException | IOException e) {
            Log.warn("Could not read a song", e);
            return;
        }
        sequencer.setTickPosition(0);
        sequencer.setLoopCount(fade ? Sequencer.LOOP_CONTINUOUSLY : 0);
        musicOutput.reset(gain(musicVolume));
        sequencer.start();
    }

    private void fadeOut() {
        double from = gain(musicVolume);
        int steps = 20;
        for (int step = steps - 1; step >= 0; step--) {
            musicOutput.setGain((from * step) / steps);
            try {
                Thread.sleep(FADE_MILLIS / steps);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void stopSequencer() {
        if ((sequencer != null) && sequencer.isOpen()) {
            sequencer.stop();
        }
        if (musicOutput != null) {
            musicOutput.silence();
        }
    }

    private boolean openMusic() {
        if (sequencer != null) {
            return true;
        }
        if (!musicOutage.isOver()) {
            return false;
        }
        try {
            synthesizer = devices.synthesizer();
            synthesizer.open();
            sequencer = MidiSystem.getSequencer(false);
            sequencer.open();
            musicOutput = new MidiVolumeReceiver(synthesizer.getReceiver());
            sequencer.getTransmitter().setReceiver(musicOutput);
            musicOutage.works();
            return true;
        } catch (MidiUnavailableException | IllegalArgumentException | SecurityException e) {
            if (sequencer != null) {
                sequencer.close();
                sequencer = null;
            }
            if (synthesizer != null) {
                synthesizer.close();
                synthesizer = null;
            }
            musicOutput = null;
            musicOutage.fail("No MIDI synthesizer available; no music for now", e);
            return false;
        }
    }

    /**
     * Returns the standard MIDI file inside an RMID file (a RIFF container, which Java's MIDI
     * reader does not accept and at least one 317 song uses), or {@code midi} itself if it is not
     * RMID.
     */
    static byte[] unwrapRmid(byte[] midi) {
        if ((midi.length < 12) || !tagAt(midi, 0, "RIFF") || !tagAt(midi, 8, "RMID")) {
            return midi;
        }
        int pos = 12;
        while ((pos + 8) <= midi.length) {
            int size = (midi[pos + 4] & 0xff) | ((midi[pos + 5] & 0xff) << 8)
                | ((midi[pos + 6] & 0xff) << 16) | ((midi[pos + 7] & 0xff) << 24);
            if ((size < 0) || (size > (midi.length - pos - 8))) {
                break;
            }
            if (tagAt(midi, pos, "data")) {
                return Arrays.copyOfRange(midi, pos + 8, pos + 8 + size);
            }
            pos += 8 + size + (size & 1); // chunks are padded to an even size
        }
        return midi;
    }

    private static boolean tagAt(byte[] data, int offset, String tag) {
        for (int i = 0; i < 4; i++) {
            if (data[offset + i] != tag.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Converts hundredths of a decibel to an amplitude factor: 0 is 1.0, -600 is about 0.5.
     */
    static double gain(int centibels) {
        return Math.min(1.0, Math.pow(10.0, centibels / 2000.0));
    }

    /**
     * Passes MIDI through to the synthesizer with every channel's volume (controller 7) scaled by a
     * gain. Songs set channel volumes themselves, so the scaling has to be applied to each of their
     * messages, and re-applied to every channel when the gain changes.
     */
    static final class MidiVolumeReceiver implements Receiver {

        private static final int CHANNEL_VOLUME = 7;
        private static final int ALL_SOUND_OFF = 120;
        private static final int ALL_NOTES_OFF = 123;
        /**
         * The General MIDI default for a channel that has not set its volume.
         */
        private static final int DEFAULT_VOLUME = 100;

        private final Receiver target;
        private final int[] channelVolume = new int[16];
        private double gain = 1.0;

        MidiVolumeReceiver(Receiver target) {
            this.target = target;
            Arrays.fill(channelVolume, DEFAULT_VOLUME);
        }

        @Override
        public synchronized void send(MidiMessage message, long timeStamp) {
            if ((message instanceof ShortMessage sm)
                && (sm.getCommand() == ShortMessage.CONTROL_CHANGE)
                && (sm.getData1() == CHANNEL_VOLUME)) {
                channelVolume[sm.getChannel()] = sm.getData2();
                sendVolume(sm.getChannel());
                return;
            }
            target.send(message, timeStamp);
        }

        synchronized void setGain(double gain) {
            this.gain = gain;
            for (int channel = 0; channel < 16; channel++) {
                sendVolume(channel);
            }
        }

        /**
         * Forgets the previous song's channel volumes and applies {@code gain}.
         */
        synchronized void reset(double gain) {
            Arrays.fill(channelVolume, DEFAULT_VOLUME);
            setGain(gain);
        }

        /**
         * Stops every sounding note; stopping the sequencer alone can leave notes hanging.
         */
        synchronized void silence() {
            for (int channel = 0; channel < 16; channel++) {
                control(channel, ALL_NOTES_OFF, 0);
                control(channel, ALL_SOUND_OFF, 0);
            }
        }

        private void sendVolume(int channel) {
            control(channel, CHANNEL_VOLUME, (int) Math.round(channelVolume[channel] * gain));
        }

        private void control(int channel, int controller, int value) {
            try {
                target.send(new ShortMessage(ShortMessage.CONTROL_CHANGE, channel, controller, value), -1);
            } catch (InvalidMidiDataException e) {
                throw new IllegalStateException(e); // values are always in range
            }
        }

        @Override
        public void close() {
            target.close();
        }

    }

}
