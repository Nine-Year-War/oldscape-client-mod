/**
 * The ISAAC stream cipher used to obfuscate packet opcodes.
 *
 * <p>This is a dependency-free replacement for {@code org.apache.commons.math3.random.ISAACRandom}
 * (commons-math3 is no longer maintained). It reproduces that implementation's output
 * exactly, including its seeding rule: when the seed is shorter than 256 words, the remaining words
 * are filled with a Mersenne-Twister-style recurrence rather than zeros. The client never needs that,
 * because it always passes 256 words of which all but the first four are zeros (see
 * {@link LoginAttempt}). That is classic ISAAC, which is what servers use.
 *
 * <p>Equivalence with commons-math3 is checked by {@code IsaacRandomTest}.
 */
public final class IsaacRandom {

    private static final int SIZE_L = 8;
    private static final int SIZE = 1 << SIZE_L;
    private static final int H_SIZE = SIZE >> 1;
    private static final int MASK = (SIZE - 1) << 2;
    private static final int GOLDEN_RATIO = 0x9e3779b9;

    private final int[] rsl = new int[SIZE];
    private final int[] mem = new int[SIZE];
    private final int[] arr = new int[8];
    private int count;
    private int a;
    private int b;
    private int c;

    public IsaacRandom(int[] seed) {
        int seedLen = Math.min(seed.length, SIZE);
        System.arraycopy(seed, 0, rsl, 0, seedLen);
        for (int j = seedLen; j < SIZE; j++) {
            long k = rsl[j - seedLen];
            rsl[j] = (int) ((0x6c078965L * (k ^ (k >> 30)) + j) & 0xffffffffL);
        }
        init();
    }

    /**
     * Returns the next keystream word.
     */
    public int nextInt() {
        if (count < 0) {
            isaac();
            count = SIZE - 1;
        }
        return rsl[count--];
    }

    private void isaac() {
        int i = 0;
        int j = H_SIZE;
        b += ++c;
        while (i < H_SIZE) {
            round(i++, j++);
        }
        j = 0;
        while (j < H_SIZE) {
            round(i++, j++);
        }
    }

    private void round(int i, int j) {
        a ^= switch (i & 3) {
            case 0 -> a << 13;
            case 1 -> a >>> 6;
            case 2 -> a << 2;
            default -> a >>> 16;
        };
        a += mem[j];
        int x = mem[i];
        int y = mem[(x & MASK) >> 2] + a + b;
        mem[i] = y;
        b = mem[((y >> SIZE_L) & MASK) >> 2] + x;
        rsl[i] = b;
    }

    private void init() {
        a = b = c = 0;
        java.util.Arrays.fill(arr, GOLDEN_RATIO);
        for (int j = 0; j < 4; j++) {
            shuffle();
        }
        for (int pass = 0; pass < 2; pass++) {
            int[] src = (pass == 0) ? rsl : mem;
            for (int j = 0; j < SIZE; j += 8) {
                for (int k = 0; k < 8; k++) {
                    arr[k] += src[j + k];
                }
                shuffle();
                System.arraycopy(arr, 0, mem, j, 8);
            }
        }
        isaac();
        count = SIZE - 1;
    }

    private void shuffle() {
        arr[0] ^= arr[1] << 11; arr[3] += arr[0]; arr[1] += arr[2];
        arr[1] ^= arr[2] >>> 2; arr[4] += arr[1]; arr[2] += arr[3];
        arr[2] ^= arr[3] << 8;  arr[5] += arr[2]; arr[3] += arr[4];
        arr[3] ^= arr[4] >>> 16; arr[6] += arr[3]; arr[4] += arr[5];
        arr[4] ^= arr[5] << 10; arr[7] += arr[4]; arr[5] += arr[6];
        arr[5] ^= arr[6] >>> 4; arr[0] += arr[5]; arr[6] += arr[7];
        arr[6] ^= arr[7] << 8;  arr[1] += arr[6]; arr[7] += arr[0];
        arr[7] ^= arr[0] >>> 9; arr[2] += arr[7]; arr[0] += arr[1];
    }

}
