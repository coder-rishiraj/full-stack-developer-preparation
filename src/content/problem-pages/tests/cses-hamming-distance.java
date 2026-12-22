import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Hamming Distance page (run by `npm run problems:verify`).
 * Small inputs are compared with a brute force on the characters. For the largest inputs (n =
 * 20,000) the answer is known from the construction: all strings have an even number of ones, so
 * all distances are even, and one pair is planted at distance 2.
 * The rung that compares characters (method "compare") gets n up to 1,500 only. The search over
 * all 2^k words (method "spread") gets k up to 16 only, because of its memory.
 */
class Tests {
    static int cases = 0;
    static int mostStrings = 20_000;
    static int longest = 30;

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

    static int bruteForce(List<String> strings) {
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < strings.size(); i++) {
            for (int j = 0; j < i; j++) {
                int d = 0;
                for (int p = 0; p < strings.get(i).length(); p++) {
                    d += Math.abs(strings.get(i).charAt(p) - strings.get(j).charAt(p));
                }
                best = Math.min(best, d);
            }
        }
        return best;
    }

    static void check(List<String> strings, int expected) throws Exception {
        int n = strings.size();
        int k = n == 0 ? 0 : strings.get(0).length();
        if (n < 2 || n > 20_000 || k < 1 || k > 30) throw new IllegalStateException("bad test case: n = " + n + ", k = " + k);
        for (String s : strings) {
            if (!s.matches("[01]{" + k + "}")) throw new IllegalStateException("bad string: " + s);
        }
        if (n <= 300 && bruteForce(strings) != expected) throw new IllegalStateException("bad expected value " + expected);
        if (n > mostStrings || k > longest) return;
        String got = run(n + " " + k + "\n" + String.join("\n", strings) + "\n").trim();
        if (!got.equals(Integer.toString(expected))) {
            throw new AssertionError("n = " + n + ", k = " + k + ": expected " + expected + " but got " + got);
        }
        cases++;
    }

    static void refuse(int expected, String... strings) throws Exception {
        try {
            check(List.of(strings), expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + List.of(strings));
    }

    static String text(long word, int k) {
        String s = Long.toBinaryString(word);
        return "0".repeat(k - s.length()) + s;
    }

    /** n different strings with an even number of ones; two of them at distance 2. */
    static List<String> evenStrings(int n, int k, Random random) {
        Set<String> chosen = new LinkedHashSet<>();
        chosen.add(text(0, k));
        chosen.add(text(3, k));
        while (chosen.size() < n) {
            long word = (random.nextLong() >>> 1) % (1L << (k - 1));
            chosen.add(text(2 * word + Long.bitCount(word) % 2, k));
        }
        List<String> list = new ArrayList<>(chosen);
        Collections.shuffle(list, random);
        return list;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("compare")) mostStrings = 1_500;
            if (m.getName().equals("spread")) longest = 16;
        }
        refuse(0, "101");
        refuse(1, "10", "110");
        refuse(1, "12", "10");
        refuse(31, "0".repeat(31), "1".repeat(31));
        refuse(2, "110111", "001000", "100001", "101000", "101110");

        // Examples, dry runs, edge cases and traces on the page
        check(List.of("110111", "001000", "100001", "101000", "101110"), 1);
        check(List.of("101", "010"), 3);
        check(List.of("000", "011"), 2);
        check(List.of("000", "111"), 3);
        check(List.of("01", "10", "01"), 0);
        check(List.of("0", "1", "0"), 0);
        check(List.of("0", "1"), 1);
        check(List.of("0111", "1000"), 4);
        check(List.of("0".repeat(30), "1".repeat(30)), 30);
        check(List.of("0".repeat(16), "1".repeat(16)), 16);

        Random random = new Random(2136);
        for (int t = 0; t < 1_500; t++) {
            int k = 1 + random.nextInt(t % 3 == 0 ? 30 : 12);
            int n = 2 + random.nextInt(t % 5 == 0 ? 60 : 6);
            List<String> strings = new ArrayList<>();
            for (int i = 0; i < n; i++) strings.add(text((random.nextLong() >>> 1) % (1L << k), k));
            check(strings, bruteForce(strings));
        }

        // Large inputs with a known answer
        check(evenStrings(1_500, 30, random), 2);
        check(evenStrings(1_500, 16, random), 2);
        check(evenStrings(20_000, 30, random), 2);
        check(evenStrings(20_000, 16, random), 2);
        List<String> withTwin = evenStrings(19_999, 30, random);
        withTwin.add(withTwin.get(12_345));
        check(withTwin, 0);
        System.out.println("PASS " + cases + " cases");
    }
}
