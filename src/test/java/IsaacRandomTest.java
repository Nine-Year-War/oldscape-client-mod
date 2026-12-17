import org.apache.commons.math3.random.ISAACRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link IsaacRandom} keys the packet opcode cipher, so it must produce exactly the stream the
 * commons-math3 implementation it replaced did; otherwise logins break.
 */
class IsaacRandomTest {

    @Test
    void matchesCommonsMathForLoginSizedSeeds() {
        SplittableRandom random = new SplittableRandom(317);
        for (int trial = 0; trial < 2_000; trial++) {
            int[] seed = random.ints(4).toArray();
            assertSameStream(seed, 1_500);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 3, 255, 256, 257, 400})
    void matchesCommonsMathForAnySeedLength(int length) {
        int[] seed = new SplittableRandom(length).ints(length).toArray();
        assertSameStream(seed, 2_000);
    }

    @Test
    void doesNotReadSeedAfterConstruction() {
        int[] seed = {1, 2, 3, 4};
        IsaacRandom isaac = new IsaacRandom(seed);
        seed[0] = 99;
        assertEquals(new ISAACRandom(new int[]{1, 2, 3, 4}).nextInt(), isaac.nextInt());
    }

    private static void assertSameStream(int[] seed, int words) {
        ISAACRandom expected = new ISAACRandom(seed.clone());
        IsaacRandom actual = new IsaacRandom(seed.clone());
        for (int i = 0; i < words; i++) {
            assertEquals(expected.nextInt(), actual.nextInt(), "word " + i);
        }
    }

}
