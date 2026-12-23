import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/**
 * What is typed when the server asks for something, in the whole client.
 */
@EnabledIfSystemProperty(named = "rs317.cacheDir", matches = ".+")
class ChatInputTest {

    private static TestClient client;

    @BeforeAll
    static void load() throws IOException {
        client = TestClient.load(new TestClient());
    }

    @BeforeEach
    void enter() throws Exception {
        client.enter();
    }

    @ParameterizedTest
    @CsvSource({"28, 28", "0, 0", "2147483647, 2147483647", "2147483648, 2147483647", "9999999999, 2147483647"})
    void theAmountIsSent(String typed, int sent) {
        client.receive(PacketIn.INPUT_AMOUNT, new PacketWriter());
        client.out.position = 0;
        client.out.random = new IsaacRandom(new int[256]);

        for (char c : (typed + "\n").toCharArray()) {
            client.keyQueue[client.keyQueueWritePos] = c;
            client.keyQueueWritePos = (client.keyQueueWritePos + 1) & 0x7f;
        }
        client.handleInputKey();

        int opcode = 208 + new IsaacRandom(new int[256]).nextInt();
        assertArrayEquals(new PacketWriter().p1(opcode).p4(sent).bytes(), Arrays.copyOf(client.out.data, client.out.position));
    }

}
