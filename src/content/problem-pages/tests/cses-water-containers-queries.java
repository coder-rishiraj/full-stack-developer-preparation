import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Water Containers Queries page (run by `npm run problems:verify`).
 * Small volumes: a table of all states (water in A, water in B) is filled by repeating all six moves until
 * nothing changes. This is done for ALL a, b up to 14 and all x up to 16. For larger volumes, the expected
 * answer comes from BigInteger.gcd, and the rule itself is compared with the table for all small volumes.
 * Slow rungs: the program that visits all states (method "search") only gets a, b up to 1,500, the program
 * that pours again and again (method "pour") only gets a up to 20,000.
 */
class Tests {
    static int cases = 0;
    static int largest = Integer.MAX_VALUE;                     // largest volume for this program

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

    /** result[x] = can A hold x units? Found by repeating all moves until no new state appears. */
    static boolean[] table(int a, int b) {
        boolean[][] can = new boolean[a + 1][b + 1];
        can[0][0] = true;
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int p = 0; p <= a; p++) {
                for (int q = 0; q <= b; q++) {
                    if (!can[p][q]) continue;
                    int all = p + q;
                    int[][] next = {{a, q}, {p, b}, {0, q}, {p, 0}, {Math.max(0, all - b), Math.min(b, all)}, {Math.min(a, all), Math.max(0, all - a)}};
                    for (int[] s : next) {
                        if (!can[s[0]][s[1]]) changed = can[s[0]][s[1]] = true;
                    }
                }
            }
        }
        boolean[] result = new boolean[a + 1];
        for (int p = 0; p <= a; p++) for (int q = 0; q <= b; q++) result[p] |= can[p][q];
        return result;
    }

    static boolean rule(int a, int b, int x) {
        return x <= a && x % BigInteger.valueOf(a).gcd(BigInteger.valueOf(b)).intValue() == 0;
    }

    static void check(List<int[]> tests) throws Exception {
        if (tests.isEmpty() || tests.size() > 1000) throw new IllegalStateException("bad number of tests: " + tests.size());
        StringBuilder in = new StringBuilder();
        List<int[]> used = new ArrayList<>();
        for (int[] t : tests) {
            for (int v : t) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
            if (Math.max(t[0], t[1]) <= largest) used.add(t);
        }
        if (used.isEmpty()) return;
        in.append(used.size()).append('\n');
        for (int[] t : used) in.append(t[0]).append(' ').append(t[1]).append(' ').append(t[2]).append('\n');
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != used.size()) throw new AssertionError("expected " + used.size() + " lines, got " + got.length);
        for (int i = 0; i < got.length; i++) {
            int[] t = used.get(i);
            String want = rule(t[0], t[1], t[2]) ? "YES" : "NO";
            if (!got[i].equals(want)) {
                throw new AssertionError(t[0] + " " + t[1] + " " + t[2] + ": expected " + want + ", got " + got[i]);
            }
            cases++;
        }
    }

    static void check(int a, int b, int x, boolean expected) throws Exception {
        if (rule(a, b, x) != expected) throw new IllegalStateException("bad expected value: " + a + " " + b + " " + x);
        check(List.of(new int[] {a, b, x}));
    }

    static void refuse(int a, int b, int x) throws Exception {
        try {
            check(List.of(new int[] {a, b, x}));
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("search")) largest = 1_500;
            if (m.getName().equals("pour")) largest = 20_000;
        }
        refuse(0, 1, 1);
        refuse(1, 1_000_000_001, 1);
        refuse(1, 1, 0);

        // Examples, dry runs and edge cases of the page
        check(5, 3, 4, true);
        check(1, 1, 1, true);
        check(1, 1, 2, false);
        check(2, 2, 1, false);
        check(123, 456, 42, true);
        check(1000, 999, 123, true);
        check(1000, 998, 123, false);
        check(6, 4, 2, true);
        check(6, 4, 3, false);
        check(3, 5, 4, false);
        check(3, 5, 1, true);
        check(6, 4, 6, true);
        check(6, 4, 8, false);
        check(3, 7, 2, true);
        check(1, 1_000_000_000, 1, true);
        check(1_000_000_000, 1, 999_999_999, true);
        check(1_000_000_000, 999_999_999, 500_000_000, true);
        check(1_000_000_000, 1_000_000_000, 500_000_000, false);
        check(1_000_000_000, 1_000_000_000, 1_000_000_000, true);
        check(701_408_733, 433_494_437, 5, true);

        List<int[]> list = new ArrayList<>();
        for (int a = 1; a <= 14; a++) {
            for (int b = 1; b <= 14; b++) {
                boolean[] can = table(a, b);
                for (int x = 1; x <= 16; x++) {
                    if (rule(a, b, x) != (x <= a && can[x])) throw new IllegalStateException("the rule is wrong");
                    list.add(new int[] {a, b, x});
                    if (list.size() == 1000) {
                        check(list);
                        list.clear();
                    }
                }
            }
        }
        check(list);
        Random random = new Random(3214);
        for (int most : new int[] {60, 1_500, 20_000, 1_000_000_000}) {
            list.clear();
            for (int i = 0; i < (most == 1_500 ? 200 : 1000); i++) {
                int g = 1 + random.nextInt(most < 1_000 ? 6 : 50);
                int a = g * (1 + random.nextInt(most / g)), b = g * (1 + random.nextInt(most / g));
                int x = i % 3 == 0 ? 1 + random.nextInt(most) : 1 + random.nextInt(a);
                if (i % 3 == 1) x = Math.max(g, x / g * g);
                list.add(new int[] {a, b, x});
            }
            check(list);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
