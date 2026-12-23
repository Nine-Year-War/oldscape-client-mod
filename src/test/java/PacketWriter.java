import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Writes packets the way the server does, without the client's own {@link Buffer}. The letters in the
 * names are explained there.
 */
final class PacketWriter {

    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private int bitBuffer;
    private int bitCount;

    byte[] bytes() {
        if (bitCount > 0) {
            bits(8 - bitCount, 0);
        }
        return bytes.toByteArray();
    }

    PacketWriter p1(int value) {
        bytes.write(value);
        return this;
    }

    PacketWriter p1a(int value) {
        return p1(value + 128);
    }

    PacketWriter p1c(int value) {
        return p1(-value);
    }

    PacketWriter p1s(int value) {
        return p1(128 - value);
    }

    PacketWriter p2(int value) {
        return p1(value >> 8).p1(value);
    }

    PacketWriter p2a(int value) {
        return p1(value >> 8).p1a(value);
    }

    PacketWriter p2le(int value) {
        return p1(value).p1(value >> 8);
    }

    PacketWriter p2lea(int value) {
        return p1a(value).p1(value >> 8);
    }

    PacketWriter p4(int value) {
        return p2(value >> 16).p2(value);
    }

    PacketWriter p8(long value) {
        return p4((int) (value >> 32)).p4((int) value);
    }

    PacketWriter text(String value) {
        return raw(value.getBytes(StandardCharsets.ISO_8859_1)).p1('\n');
    }

    PacketWriter raw(byte[] value) {
        bytes.writeBytes(value);
        return this;
    }

    PacketWriter bits(int count, int value) {
        for (int i = count - 1; i >= 0; i--) {
            bitBuffer = (bitBuffer << 1) | ((value >> i) & 1);
            if (++bitCount == 8) {
                bytes.write(bitBuffer);
                bitBuffer = 0;
                bitCount = 0;
            }
        }
        return this;
    }

    /**
     * A whole packet: the opcode, the length if packets of this type can have different ones, and the
     * contents.
     */
    static byte[] packet(int opcode, PacketWriter contents) {
        byte[] data = contents.bytes();
        PacketWriter packet = new PacketWriter().p1(opcode);
        if (PacketIn.SIZE[opcode] == -1) {
            packet.p1(data.length);
        } else if (PacketIn.SIZE[opcode] == -2) {
            packet.p2(data.length);
        } else if (PacketIn.SIZE[opcode] != data.length) {
            throw new IllegalArgumentException("packet " + opcode + " has " + PacketIn.SIZE[opcode] + " bytes, not " + data.length);
        }
        return packet.raw(data).bytes();
    }

}
