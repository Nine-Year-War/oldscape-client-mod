/**
 * A {@link SoundEnvelope} is essentially a curve and can be visualized similarly to <a href="https://docs.unity3d.com/Manual/EditingCurves.html">unity curves</a>.
 * Their main function is to provide shapes for sound related modifiers to take the form of.
 *
 * @see SoundTone
 */
public class SoundEnvelope {

    public int length;
    public int[] shapeDelta;
    public int[] shapePeak;
    public int start;
    public int end;
    public int form;
    public int threshold;
    public int position;
    public int delta;
    public int amplitude;
    public int ticks;

    /**
     * Starts with a straight ramp from 0 to full. A filter's range envelope only has its shape in
     * the data when the filter changes over the sound ({@link SoundFilter#read}); otherwise it was
     * left empty and evaluating it threw. In that case the filter's start and end settings are
     * equal, so the envelope's value has no effect and any shape is correct.
     */
    public SoundEnvelope() {
        length = 2;
        shapeDelta = new int[]{0, 65535};
        shapePeak = new int[]{0, 65535};
    }

    public void read(Buffer in) {
        form = in.readU8();
        start = in.read32();
        end = in.read32();
        readShape(in);
    }

    public void readShape(Buffer buffer) {
        length = buffer.readU8();
        shapeDelta = new int[length];
        shapePeak = new int[length];
        for (int i = 0; i < length; i++) {
            shapeDelta[i] = buffer.readU16();
            shapePeak[i] = buffer.readU16();
        }
    }

    public void reset() {
        threshold = 0;
        position = 0;
        delta = 0;
        amplitude = 0;
        ticks = 0;
    }

    public int evaluate(int delta) {
        if (ticks >= threshold) {
            amplitude = shapePeak[position++] << 15;
            if (position >= length) {
                position = length - 1;
            }
            threshold = (int) (((double) shapeDelta[position] / 65536D) * (double) delta);
            if (threshold > ticks) {
                this.delta = ((shapePeak[position] << 15) - amplitude) / (threshold - ticks);
            }
        }
        amplitude += this.delta;
        ticks++;
        return (amplitude - this.delta) >> 15;
    }

}
