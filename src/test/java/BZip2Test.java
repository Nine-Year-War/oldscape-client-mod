import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * The cache stores bzip2 data without the 4-byte "BZh1" header; {@link BZip2} must put it back.
 */
class BZip2Test {

    private static final byte[] PLAIN = createPlain();

    @Test
    void decompressesHeaderlessData() throws IOException {
        assertArrayEquals(PLAIN, BZip2.decompress(headerless(PLAIN)));
    }

    @Test
    void decompressesFromAnOffset() throws IOException {
        byte[] packed = headerless(PLAIN);
        byte[] framed = new byte[packed.length + 10];
        System.arraycopy(packed, 0, framed, 6, packed.length);

        assertArrayEquals(PLAIN, BZip2.decompress(framed, 6, packed.length));
    }

    @Test
    void fillsAProvidedBuffer() throws IOException {
        byte[] dst = new byte[PLAIN.length];
        byte[] result = BZip2.decompress(headerless(PLAIN), 0, headerless(PLAIN).length, dst);

        assertSame(dst, result);
        assertArrayEquals(PLAIN, dst);
    }

    private static byte[] headerless(byte[] plain) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (BZip2CompressorOutputStream out = new BZip2CompressorOutputStream(bytes, 1)) {
            out.write(plain);
        }
        byte[] packed = bytes.toByteArray();
        return Arrays.copyOfRange(packed, 4, packed.length);
    }

    private static byte[] createPlain() {
        byte[] data = new byte[50_000];
        SplittableRandom random = new SplittableRandom(317);
        for (int i = 0; i < data.length; i++) {
            data[i] = (byte) ((i % 97 < 60) ? 'a' + (i % 7) : random.nextInt(256));
        }
        return data;
    }

}
