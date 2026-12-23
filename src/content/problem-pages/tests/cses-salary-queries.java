import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Salary Queries page (run by `npm run problems:verify`).
 * Small companies are compared with a plain count over all employees. Large inputs only use salaries from
 * 1 to 1,000 times a fixed factor, so that the test can count with a small table of 1,000 numbers.
 * That shares no code with the page. One more large input has only different salaries and a known answer.
 * Slow rungs: the program that looks at every employee (method "scan") only gets inputs with at most
 * 20 million looks. The program with the sorted array (method "move") gets the input that shifts the whole
 * array at every change with 50,000 changes instead of 200,000.
 */
class Tests {
    static int cases = 0;
    static long mostLooks = Long.MAX_VALUE;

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

    /** queries = {type, first, second} with type '!' or '?'. */
    static void guard(int[] p, int[][] queries) {
        int n = p.length, q = queries.length;
        if (n < 1 || n > 200_000 || q < 1 || q > 200_000) throw new IllegalStateException("bad size: " + n + " " + q);
        for (int v : p) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad salary: " + v);
        for (int[] g : queries) {
            if (g[0] != '!' && g[0] != '?') throw new IllegalStateException("bad type");
            if (g[1] < 1 || g[2] < 1 || g[2] > 1_000_000_000) throw new IllegalStateException("bad query");
            if (g[0] == '!' && g[1] > n) throw new IllegalStateException("bad employee: " + g[1]);
            if (g[0] == '?' && g[1] > g[2]) throw new IllegalStateException("bad range");
        }
    }

    static int[] plain(int[] p, int[][] queries) {
        int[] now = p.clone(), out = new int[queries.length];
        int size = 0;
        for (int[] g : queries) {
            if (g[0] == '!') {
                now[g[1] - 1] = g[2];
            } else {
                int count = 0;
                for (int v : now) if (v >= g[1] && v <= g[2]) count++;
                out[size++] = count;
            }
        }
        return java.util.Arrays.copyOf(out, size);
    }

    static void compare(int[] p, int[][] queries, int[] want) throws Exception {
        guard(p, queries);
        long looks = 0;
        for (int[] g : queries) if (g[0] == '?') looks += p.length;
        if (looks > mostLooks) return;
        StringBuilder in = new StringBuilder().append(p.length).append(' ').append(queries.length).append('\n');
        for (int v : p) in.append(v).append(' ');
        in.append('\n');
        for (int[] g : queries) in.append((char) g[0]).append(' ').append(g[1]).append(' ').append(g[2]).append('\n');
        String text = run(in.toString()).trim();
        String[] got = text.isEmpty() ? new String[0] : text.split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " lines, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("n = " + p.length + ", answer " + (i + 1) + ": expected " + want[i] + " but got " + got[i]);
            }
        }
        cases++;
    }

    static void check(int[] p, int[][] queries) throws Exception {
        guard(p, queries);
        compare(p, queries, plain(p, queries));
    }

    /** queries as text, for example "? 1 5, ! 2 7". */
    static void check(int[] p, String queries, int... expected) throws Exception {
        String[] parts = queries.split(", ");
        int[][] g = new int[parts.length][];
        for (int i = 0; i < g.length; i++) {
            String[] t = parts[i].split(" ");
            g[i] = new int[] {t[0].charAt(0), Integer.parseInt(t[1]), Integer.parseInt(t[2])};
        }
        guard(p, g);
        if (!java.util.Arrays.equals(plain(p, g), expected)) throw new IllegalStateException("bad expected values: " + queries);
        compare(p, g, expected);
    }

    static void refuse(int[] p, String queries) throws Exception {
        try {
            check(p, queries);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** Salaries are 1..1000 times factor; counted with a table over these 1,000 levels. */
    static void large(Random random, int n, int q, int percentAsk, int factor) throws Exception {
        int[] level = new int[n], p = new int[n], table = new int[1001], want = new int[q];
        for (int k = 0; k < n; k++) {
            level[k] = 1 + random.nextInt(1000);
            p[k] = level[k] * factor;
            table[level[k]]++;
        }
        int size = 0;
        int[][] g = new int[q][];
        for (int i = 0; i < q; i++) {
            if (random.nextInt(100) < percentAsk) {
                int a = 1 + random.nextInt(1_000_000_000), b = 1 + random.nextInt(1_000_000_000);
                if (a > b) {
                    int h = a;
                    a = b;
                    b = h;
                }
                g[i] = new int[] {'?', a, b};
                for (int l = 1; l <= 1000; l++) if (l * factor >= a && l * factor <= b) want[size] += table[l];
                size++;
            } else {
                int k = random.nextInt(n);
                table[level[k]]--;
                level[k] = 1 + random.nextInt(1000);
                table[level[k]]++;
                g[i] = new int[] {'!', k + 1, level[k] * factor};
            }
        }
        compare(p, g, java.util.Arrays.copyOf(want, size));
    }

    public static void main(String[] args) throws Exception {
        boolean shifts = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("scan")) mostLooks = 20_000_000;
            if (m.getName().equals("move")) shifts = true;
        }
        refuse(new int[] {1, 2}, "? 2 1");
        refuse(new int[] {1, 2}, "! 3 1");
        refuse(new int[] {1, 2}, "! 0 1");
        refuse(new int[] {1, 2}, "! 1 0");
        refuse(new int[] {1, 2}, "? 1 1000000001");
        refuse(new int[] {1, 2}, "+ 1 1");
        refuse(new int[] {0}, "? 1 1");

        // Examples, dry runs and edge cases of the page
        check(new int[] {3, 7, 2, 2, 5}, "? 2 3, ! 3 6, ? 2 3", 3, 2);
        check(new int[] {10, 40, 20, 40}, "? 15 45, ! 2 5, ? 1 9, ? 41 50, ! 4 20, ? 20 20, ? 5 40", 3, 1, 0, 2, 4);
        check(new int[] {7}, "? 7 7, ? 1 6, ? 8 9", 1, 0, 0);
        check(new int[] {5, 5, 5}, "? 5 5, ! 2 5, ? 5 5, ? 1 4", 3, 3, 0);
        check(new int[] {10, 20, 30}, "? 11 19, ? 1 9, ? 31 99, ? 15 25", 0, 0, 0, 1);
        check(new int[] {10, 20}, "! 1 30, ! 1 10, ? 1 15, ? 30 30", 1, 0);
        check(new int[] {1, 1_000_000_000}, "? 1 1000000000, ? 1000000000 1000000000, ! 1 1000000000, ? 1000000000 1000000000, ? 1 1", 2, 1, 2, 0);
        check(new int[] {4, 8}, "! 1 8, ! 2 4");
        // The stored official tests
        check(new int[] {7, 9, 10, 2, 8, 3, 4, 7, 1, 6},
            "? 2 2, ? 1 8, ? 9 10, ? 3 10, ? 1 9, ? 4 10, ? 2 4, ? 1 6, ? 1 1, ? 6 9", 1, 8, 2, 8, 9, 7, 3, 5, 1, 5);
        check(new int[] {9, 9, 1, 4, 3, 2, 10, 1, 2, 1},
            "? 1 5, ? 3 9, ? 2 5, ! 5 1, ? 2 5, ? 2 4, ? 3 10, ? 2 6, ? 7 7, ? 3 7", 7, 4, 4, 3, 3, 4, 3, 0, 1);
        check(new int[] {5, 2, 8, 7, 1, 1, 2, 6, 3, 1},
            "? 1 3, ? 2 3, ? 1 4, ! 9 10, ? 6 6, ! 3 3, ? 1 5, ! 6 2, ? 4 10, ? 6 10", 6, 3, 6, 1, 7, 4, 3);
        check(new int[] {2, 2, 8, 1, 7, 10, 3, 5, 7, 2},
            "? 4 6, ! 9 9, ! 4 1, ! 4 8, ! 4 2, ! 2 8, ! 6 7, ! 9 5, ! 6 6, ! 2 10", 1);
        check(new int[] {2, 10, 1, 2, 4, 8, 7, 3, 6, 1},
            "! 4 1, ! 9 4, ! 4 8, ! 7 7, ! 4 4, ! 5 8, ! 9 5, ! 8 2, ! 2 7, ! 9 1");
        check(new int[] {3, 4}, "? 1 7", 2);

        // Random small companies: few and many different salaries
        Random random = new Random(1144);
        for (int round = 0; round < 1500; round++) {
            int n = 1 + random.nextInt(round % 10 == 0 ? 150 : 12), q = 1 + random.nextInt(round % 10 == 0 ? 300 : 30);
            int most = new int[] {4, 15, 60, 1_000_000_000}[round % 4];
            int[] p = new int[n];
            for (int k = 0; k < n; k++) p[k] = 1 + random.nextInt(most);
            int[][] g = new int[q][];
            for (int i = 0; i < q; i++) {
                int a = 1 + random.nextInt(most), b = 1 + random.nextInt(most);
                if (random.nextBoolean()) g[i] = new int[] {'!', 1 + random.nextInt(n), b};
                else g[i] = new int[] {'?', Math.min(a, b), Math.max(a, b)};
            }
            check(p, g);
        }
        // Large inputs
        large(random, 100, 200_000, 50, 1_000_000);
        large(random, 200_000, 100, 90, 1_000_000);
        large(random, 200_000, 200_000, 50, 999_983);
        large(random, 200_000, 200_000, 100, 1);
        // All salaries different, one employee jumps between the two ends; every fourth query asks
        int n = 200_000, q = shifts ? 50_000 : 200_000;
        int[] p = new int[n];
        for (int k = 0; k < n; k++) p[k] = 5000 * (n - k) - 1;      // 999,999,999 down to 4,999
        int[][] g = new int[q][];
        int[] want = new int[q / 4 + 1];
        int size = 0;
        for (int i = 0; i < q; i++) {
            if (i % 4 == 3) {
                g[i] = new int[] {'?', 4_999, 999_999_999};         // everyone but employee 1
                want[size++] = n - 1;
            } else {
                g[i] = new int[] {'!', 1, i % 2 == 0 ? 1 : 1_000_000_000};
            }
        }
        compare(p, g, java.util.Arrays.copyOf(want, size));
        System.out.println("PASS " + cases + " cases");
    }
}
