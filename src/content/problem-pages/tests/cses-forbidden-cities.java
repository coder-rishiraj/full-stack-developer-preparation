import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Forbidden Cities page (run by `npm run problems:verify`).
 * The answers are compared with a reference that merges the ends of all roads that do not touch the
 * forbidden city, which shares no code with the page. For the largest networks (chain, round trip,
 * centre, branches of circles) the right answer is known from the shape.
 * Slow rungs: one search per question (method "hasRoute") and one per forbidden city (method
 * "findParts") skip networks where cities times questions is above 5,000,000. The climb is quadratic
 * only in deep trees; it is recognised by a missing field "child" and skips the same networks.
 */
class Tests {
    static int cases = 0;
    static long workLimit = Long.MAX_VALUE;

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

    static int find(int[] group, int v) {
        while (group[v] != v) v = group[v] = group[group[v]];
        return v;
    }

    /** group[v] for all cities, without the roads that touch the city c (0 = use all roads). */
    static int[] groups(int n, int[] roads, int c) {
        int[] group = new int[n + 1];
        for (int v = 1; v <= n; v++) group[v] = v;
        for (int i = 0; i < roads.length; i += 2) {
            if (roads[i] != c && roads[i + 1] != c) group[find(group, roads[i])] = find(group, roads[i + 1]);
        }
        return group;
    }

    static void validate(int n, int[] roads, int[] asked) {
        int m = roads.length / 2, q = asked.length / 3;
        if (n < 1 || n > 100_000 || roads.length % 2 != 0 || asked.length % 3 != 0) throw new IllegalStateException("bad sizes");
        if (m < 1 || m > 200_000 || q < 1 || q > 100_000) throw new IllegalStateException("bad m or q");
        for (int v : roads) if (v < 1 || v > n) throw new IllegalStateException("bad city " + v);
        for (int v : asked) if (v < 1 || v > n) throw new IllegalStateException("bad city " + v);
        int[] group = groups(n, roads, 0);
        for (int v = 1; v <= n; v++) if (find(group, v) != find(group, 1)) throw new IllegalStateException("not connected");
    }

    static boolean[] reference(int n, int[] roads, int[] asked) {
        boolean[] want = new boolean[asked.length / 3];
        int[][] known = new int[n + 1][];
        for (int i = 0; i < want.length; i++) {
            int a = asked[3 * i], b = asked[3 * i + 1], c = asked[3 * i + 2];
            if (known[c] == null) known[c] = groups(n, roads, c);
            want[i] = a != c && b != c && find(known[c], a) == find(known[c], b);
        }
        return want;
    }

    static void compare(int n, int[] roads, int[] asked, boolean[] want) throws Exception {
        if ((long) n * want.length > workLimit) return;
        StringBuilder text = new StringBuilder();
        text.append(n).append(' ').append(roads.length / 2).append(' ').append(want.length).append('\n');
        for (int i = 0; i < roads.length; i += 2) text.append(roads[i]).append(' ').append(roads[i + 1]).append('\n');
        for (int i = 0; i < asked.length; i += 3) {
            text.append(asked[i]).append(' ').append(asked[i + 1]).append(' ').append(asked[i + 2]).append('\n');
        }
        String[] got = run(text.toString()).trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " answers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals(want[i] ? "YES" : "NO")) {
                throw new AssertionError("n = " + n + (n <= 12 ? ", roads " + Arrays.toString(roads) : "") + ", question "
                        + asked[3 * i] + " " + asked[3 * i + 1] + " " + asked[3 * i + 2] + ": " + got[i]);
            }
        }
        cases++;
    }

    static void check(int n, int[] roads, int... asked) throws Exception {
        validate(n, roads, asked);
        compare(n, roads, asked, reference(n, roads, asked));
    }

    /** wanted: one letter per question, Y or N. */
    static void expect(String wanted, int n, int[] roads, int... asked) throws Exception {
        validate(n, roads, asked);
        boolean[] want = reference(n, roads, asked);
        StringBuilder letters = new StringBuilder();
        for (boolean w : want) letters.append(w ? 'Y' : 'N');
        if (!letters.toString().equals(wanted)) throw new IllegalStateException("bad expected value " + wanted + ", not " + letters);
        compare(n, roads, asked, want);
    }

    static void refuse(int n, int[] roads, int... asked) throws Exception {
        try {
            check(n, roads, asked);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(roads));
    }

    /** Every question that can be asked. */
    static int[] all(int n) {
        int[] asked = new int[3 * n * n * n];
        for (int i = 0; i < n * n * n; i++) {
            asked[3 * i] = i / n / n + 1;
            asked[3 * i + 1] = i / n % n + 1;
            asked[3 * i + 2] = i % n + 1;
        }
        return asked;
    }

    static int[] questions(int n, int q, Random r) {
        int[] asked = new int[3 * q];
        for (int i = 0; i < asked.length; i++) asked[i] = 1 + r.nextInt(n);
        return asked;
    }

    /** A random tree whose nodes hang on one of the last `reach` ones, plus extra roads; names are mixed. */
    static int[] random(int n, int extra, int reach, Random r) {
        int[] name = new int[n];
        for (int i = 0; i < n; i++) {
            int j = r.nextInt(i + 1);
            name[i] = name[j];
            name[j] = i + 1;
        }
        int m = n - 1 + extra;
        int[] roads = new int[2 * m];
        for (int i = 0; i < m; i++) {
            int a = i < n - 1 ? i + 1 : r.nextInt(n);
            int b = i < n - 1 ? a - 1 - r.nextInt(Math.min(a, reach)) : Math.max(0, a - r.nextInt(2 * reach));
            boolean swap = r.nextBoolean();
            roads[2 * i] = name[swap ? b : a];
            roads[2 * i + 1] = name[swap ? a : b];
        }
        for (int i = m - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            for (int k = 0; k < 2; k++) {
                int t = roads[2 * i + k];
                roads[2 * i + k] = roads[2 * j + k];
                roads[2 * j + k] = t;
            }
        }
        return roads;
    }

    static boolean between(int a, int b, int c) {
        return Math.min(a, b) <= c && c <= Math.max(a, b);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("hasRoute") || m.getName().equals("findParts")) workLimit = 5_000_000;
        }
        try {
            Main.class.getDeclaredField("child");
        } catch (NoSuchFieldException e) {
            workLimit = 5_000_000;
        }
        refuse(3, new int[] {1, 2}, 1, 2, 3);
        refuse(2, new int[] {1, 3}, 1, 2, 1);
        refuse(2, new int[] {1, 2}, 1, 2, 3);
        refuse(1, new int[] {}, 1, 1, 1);

        // Examples, dry runs, edge cases, and the examples for mistakes
        int[] first = {1, 2, 1, 3, 2, 3, 2, 4, 3, 4, 4, 5}, second = {1, 2, 2, 3, 3, 1, 3, 4, 4, 5, 5, 6, 6, 4, 4, 7, 7, 8};
        expect("YNY", 5, first, 1, 4, 2, 3, 5, 4, 3, 5, 2);
        expect("NYYNYYN", 8, second, 1, 8, 4, 5, 6, 4, 1, 2, 3, 5, 7, 4, 1, 3, 2, 3, 3, 4, 4, 1, 4);
        expect("YNN", 8, second, 2, 1, 4, 4, 4, 4, 8, 8, 8);
        check(5, first, all(5));
        check(8, second, all(8));
        expect("N", 1, new int[] {1, 1}, 1, 1, 1);
        expect("NY", 3, new int[] {1, 2, 1, 3}, 2, 3, 1, 2, 1, 3);
        expect("NYN", 2, new int[] {1, 2, 2, 1, 2, 2}, 1, 2, 2, 2, 2, 1, 1, 1, 1);
        expect("N", 4, new int[] {1, 3, 3, 4, 2, 3, 1, 2}, 1, 4, 3);
        // The official CSES tests stored with this site
        expect("NYYYYNNYNY", 10, new int[] {9, 5, 1, 9, 1, 2, 2, 10, 10, 4, 8, 4, 8, 6, 6, 3, 3, 7},
                9, 10, 1, 3, 1, 7, 3, 6, 9, 10, 9, 6, 1, 2, 3, 9, 3, 1, 6, 10, 8, 10, 8, 9, 10, 6, 4, 6, 4, 1);
        int[] asked = {9, 6, 8, 3, 9, 8, 5, 3, 9, 4, 6, 5, 10, 2, 5, 1, 4, 8, 3, 10, 1, 8, 1, 7, 7, 8, 9, 2, 9, 4};
        expect("NNYYYYNYNN", 10, new int[] {6, 5, 5, 1, 1, 4, 2, 4, 2, 10, 3, 1, 3, 8, 9, 8, 9, 7, 6, 8}, asked);
        expect("NNYYYYNYNN", 10, new int[] {5, 1, 6, 5, 1, 4, 2, 4, 2, 10, 3, 1, 3, 8, 9, 8, 9, 7, 6, 8}, asked);
        expect("YYYYNYYYYN", 10, new int[] {2, 5, 3, 2, 3, 6, 6, 8, 1, 8, 1, 10, 10, 4, 4, 9, 7, 9, 8, 5},
                5, 1, 7, 10, 7, 3, 5, 4, 9, 1, 9, 8, 8, 9, 1, 6, 8, 3, 9, 7, 2, 3, 8, 4, 4, 8, 3, 8, 4, 1);
        expect("YYYYYYYYYY", 10, new int[] {9, 3, 3, 10, 8, 10, 8, 6, 8, 4, 2, 4, 2, 7, 1, 7, 1, 5, 1, 8, 1, 3},
                7, 1, 9, 1, 9, 10, 6, 8, 10, 7, 10, 1, 6, 2, 4, 1, 2, 10, 8, 3, 4, 8, 7, 2, 3, 8, 6, 9, 4, 6);
        expect("YYYYYYYYYY", 10, new int[] {7, 5, 7, 9, 3, 9, 10, 3, 4, 10, 10, 2, 6, 2, 1, 6, 1, 8, 10, 2, 3, 1, 1, 2, 8, 5,
                9, 4, 6, 3, 8, 6, 3, 8, 3, 2, 6, 2, 6, 1},
                4, 2, 10, 1, 2, 7, 7, 2, 6, 6, 5, 3, 3, 1, 7, 8, 3, 4, 9, 2, 10, 5, 2, 10, 7, 6, 5, 5, 10, 7);
        expect("Y", 9, new int[] {2, 5, 3, 5, 8, 5, 4, 2, 2, 4, 3, 8, 5, 3, 5, 9, 7, 3, 6, 3, 2, 5, 3, 9, 2, 4, 6, 1, 7, 1, 1, 3},
                9, 8, 5);
        expect("Y", 8, new int[] {1, 2, 2, 3, 3, 4, 4, 5, 3, 6, 6, 7, 1, 4, 1, 6, 3, 8}, 5, 7, 3);
        expect("N", 3, new int[] {1, 2, 1, 3}, 2, 3, 1);
        Random r = new Random(44);
        for (int t = 0; t < 400; t++) {
            int n = 1 + r.nextInt(9);
            check(n, random(n, 1 + r.nextInt(6), 1 + r.nextInt(5), r), all(n));
        }
        for (int t = 0; t < 40; t++) {
            int n = 20 + r.nextInt(300);
            check(n, random(n, 1 + r.nextInt(n / 2), 1 + r.nextInt(20), r), questions(n, 2_000, r));
        }
        // The largest inputs; the answers follow from the shape
        int n = 100_000, q = 100_000;
        asked = questions(n, q, r);
        boolean[] want = new boolean[q];
        int[] chain = new int[2 * (n - 1)], centre = new int[2 * (n - 1)], ring = new int[2 * n];
        for (int i = 1; i < n; i++) {
            chain[2 * i - 2] = ring[2 * i - 2] = i;
            chain[2 * i - 1] = ring[2 * i - 1] = i + 1;
            centre[2 * i - 2] = n;
            centre[2 * i - 1] = i;
        }
        ring[2 * n - 2] = n;
        ring[2 * n - 1] = 1;
        for (int i = 0; i < q; i++) want[i] = !between(asked[3 * i], asked[3 * i + 1], asked[3 * i + 2]);
        validate(n, chain, asked);
        compare(n, chain, asked, want);
        for (int i = 0; i < q; i++) want[i] = asked[3 * i] != asked[3 * i + 2] && asked[3 * i + 1] != asked[3 * i + 2];
        validate(n, ring, asked);
        compare(n, ring, asked, want);
        for (int i = 0; i < q; i += 2) asked[3 * i + 2] = n;    // every second question forbids the centre
        for (int i = 0; i < q; i++) {
            int a = asked[3 * i], b = asked[3 * i + 1], c = asked[3 * i + 2];
            want[i] = a != c && b != c && (c != n || a == b);
        }
        validate(n, centre, asked);
        compare(n, centre, asked, want);
        // The most roads: random, with 40 different forbidden cities, so that the reference stays fast
        asked = questions(n, q, r);
        for (int i = 0; i < q; i++) asked[3 * i + 2] = 1 + asked[3 * i + 2] % 40;
        check(n, random(n, 200_000 - (n - 1), 50, r), asked);
        // A chain of circles 1-2-3-1, 3-4-5-3, ...: only the shared cities 3, 5, 7, ... can separate
        n = 99_999;
        asked = questions(n, q, r);
        int[] circles = new int[3 * (n - 1)];
        for (int v = 1, at = 0; v + 2 <= n; v += 2) {
            for (int x : new int[] {v, v + 1, v + 1, v + 2, v + 2, v}) circles[at++] = x;
        }
        for (int i = 0; i < q; i++) {
            int a = asked[3 * i], b = asked[3 * i + 1], c = asked[3 * i + 2];
            want[i] = a != c && b != c && (c % 2 == 0 || !between(a, b, c));
        }
        validate(n, circles, asked);
        compare(n, circles, asked, want);
        System.out.println("PASS " + cases + " cases");
    }
}
