import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Tests for every "public class Main" on the Moving Robots page (run by `npm run problems:verify`).
 * The input is one number from 1 to 100, so all inputs are tested. The reference works with 50 digits, walks
 * backwards from the target square and uses the symmetry of the board. It shares no code with the page.
 * Slow rung: the program with a method "tryAll" follows every path, so it only gets k up to 7.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    static String run(String input) throws Exception {
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.US_ASCII)));
            System.setOut(new PrintStream(buf, true, "US-ASCII"));
            Main.main(new String[0]);
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        return buf.toString("US-ASCII");
    }

    static void compare(String input, String want) throws Exception {
        String got = run(input).trim();
        if (!got.equals(want)) throw new AssertionError("expected " + want + " but got " + got + " for " + input);
        cases++;
    }

    static final MathContext DIGITS = new MathContext(50);
    static final String[] WANT = new String[101];

    /**
     * Fills WANT[1..100]. Works backwards from the target: reach[s] is the probability that a robot from
     * square s is on the target after k moves. By the symmetry of the board, 10 targets are enough.
     */
    static void prepare() {
        BigDecimal[] sum = new BigDecimal[101];
        Arrays.fill(sum, BigDecimal.ZERO);
        for (int r = 0; r < 4; r++) {
            for (int c = r; c < 4; c++) {
                BigDecimal weight = BigDecimal.valueOf(r == c ? 4 : 8);
                BigDecimal[] reach = new BigDecimal[64];
                Arrays.fill(reach, BigDecimal.ZERO);
                reach[8 * r + c] = BigDecimal.ONE;
                for (int k = 1; k <= 100; k++) {
                    BigDecimal[] next = new BigDecimal[64];
                    BigDecimal empty = BigDecimal.ONE;
                    for (int s = 0; s < 64; s++) {
                        BigDecimal total = BigDecimal.ZERO;
                        int ways = 0;
                        if (s >= 8) { total = total.add(reach[s - 8]); ways++; }
                        if (s < 56) { total = total.add(reach[s + 8]); ways++; }
                        if (s % 8 > 0) { total = total.add(reach[s - 1]); ways++; }
                        if (s % 8 < 7) { total = total.add(reach[s + 1]); ways++; }
                        next[s] = total.divide(BigDecimal.valueOf(ways), DIGITS);
                        empty = empty.multiply(BigDecimal.ONE.subtract(next[s]), DIGITS);
                    }
                    reach = next;
                    sum[k] = sum[k].add(empty.multiply(weight), DIGITS);
                }
            }
        }
        for (int k = 1; k <= 100; k++) WANT[k] = sum[k].setScale(6, RoundingMode.HALF_EVEN).toPlainString();
    }

    static void check(int k) throws Exception {
        if (k < 1 || k > 100) throw new IllegalStateException("bad: " + k);
        if (slow && k > 7) return;
        compare(k + "\n", WANT[k]);
    }

    static void refuse(int k) throws Exception {
        try {
            check(k);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("tryAll")) slow = true;
        prepare();
        String[][] known = {{"1", "19.673611"}, {"2", "21.280980"}, {"10", "23.120740"}, {"99", "23.556860"}, {"100", "23.556866"}};
        for (String[] pair : known) {
            if (!WANT[Integer.parseInt(pair[0])].equals(pair[1])) throw new IllegalStateException("the reference is wrong");
        }
        refuse(0);
        refuse(101);
        for (int k = 1; k <= 100; k++) check(k);            // these are all inputs
        System.out.println("PASS " + cases + " cases");
    }
}
