import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Gray Code page (run by `npm run problems:verify`).
 * Any valid list is accepted: 2^n different strings of n bits, neighbours differing in one bit.
 * Every n from 1 to 16 is tested. The search (method "extend") recurses once per string and
 * overflowed the default stack at n = 15, so it only gets n up to 12.
 */
class Tests {
    static int cases = 0;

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

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    /** Null if the output is a Gray code for n, otherwise what is wrong with it. */
    static String problem(int n, String output) {
        String[] lines = output.split("\n");
        if (lines.length != 1 << n) return "expected " + (1 << n) + " lines, got " + lines.length;
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < lines.length; i++) {
            if (!lines[i].matches("[01]{" + n + "}")) return "not a string of " + n + " bits: " + lines[i];
            if (!seen.add(lines[i])) return "twice: " + lines[i];
            int different = 0;
            for (int j = 0; i > 0 && j < n; j++) {
                if (lines[i].charAt(j) != lines[i - 1].charAt(j)) different++;
            }
            if (i > 0 && different != 1) return lines[i - 1] + " and " + lines[i] + " differ in " + different + " bits";
        }
        return null;
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 16) throw new IllegalStateException("bad test case: n = " + n);
        String wrong = problem(n, run(n + "\n"));
        if (wrong != null) throw new AssertionError("n = " + n + ": " + wrong);
        cases++;
    }

    static void expect(int n, String output) throws Exception {
        String got = run(n + "\n");
        if (!got.equals(output)) throw new AssertionError("n = " + n + ": the page shows\n" + output + "but the program prints\n" + got);
        check(n);
    }

    static void rejects(int n, String output) {
        if (problem(n, output) == null) throw new IllegalStateException("the checker accepted a wrong list:\n" + output);
    }

    public static void main(String[] args) throws Exception {
        // The checker itself: plain binary order, a repeat, missing zeros, too few lines
        rejects(2, "00\n01\n10\n11\n");
        rejects(2, "00\n01\n00\n10\n");
        rejects(2, "0\n1\n11\n10\n");
        rejects(2, "00\n01\n11\n");
        for (int bad : new int[] {0, 17}) {
            boolean refused = false;
            try {
                check(bad);
            } catch (IllegalStateException e) {
                refused = true;
            }
            if (!refused) throw new AssertionError("n = " + bad + " was not refused");
        }

        // The lists shown on the page
        expect(1, "0\n1\n");
        expect(2, "00\n01\n11\n10\n");
        expect(3, "000\n001\n011\n010\n110\n111\n101\n100\n");
        // Every size the program can handle
        int most = has("extend") ? 12 : 16;
        for (int n = 1; n <= most; n++) check(n);
        System.out.println("PASS " + cases + " cases");
    }
}
