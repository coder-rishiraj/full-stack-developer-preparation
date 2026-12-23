import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Mail Delivery page (run by `npm run problems:verify`).
 * Any valid route is accepted: it is walked street by street on the input. Whether a route exists comes from a
 * table over all sets of streets (small inputs) or from the way the input was built.
 * Slow rungs: the backtracking (a method "extend") gets at most 18 streets, and only the random inputs with at
 * most 9; the program that copies the route (a method "firstOpen") gets at most 20,000 streets.
 */
class Tests {
    static int cases = 0;
    static int streetLimit = Integer.MAX_VALUE;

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

    static long key(int a, int b) {
        return Math.min(a, b) * 1_000_000L + Math.max(a, b);
    }

    /** Refuses input that the statement does not allow. */
    static void valid(int n, int[] ends) {
        if (n < 2 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length % 2 != 0 || ends.length < 2 || ends.length > 400_000) throw new IllegalStateException("bad m");
        Set<Long> streets = new HashSet<>();
        for (int v : ends) if (v < 1 || v > n) throw new IllegalStateException("bad end: " + v);
        for (int i = 0; i < ends.length; i += 2) {
            if (ends[i] == ends[i + 1]) throw new IllegalStateException("a street from a crossing to itself");
            if (!streets.add(key(ends[i], ends[i + 1]))) throw new IllegalStateException("a street appears twice");
        }
    }

    /** at[set] = the crossings where a walk from 1 can stand after using exactly this set of streets. */
    static boolean solvable(int[] ends) {
        int m = ends.length / 2;
        long[] at = new long[1 << m];
        at[0] = 1L << 1;
        for (int set = 0; set < 1 << m; set++) {
            for (int s = 0; s < m; s++) {
                if ((set >> s & 1) != 0) continue;
                int a = ends[2 * s], b = ends[2 * s + 1];
                if ((at[set] >> a & 1) != 0) at[set | 1 << s] |= 1L << b;
                if ((at[set] >> b & 1) != 0) at[set | 1 << s] |= 1L << a;
            }
        }
        return (at[(1 << m) - 1] >> 1 & 1) != 0;
    }

    static String wrong(int[] ends, String[] got) {
        int m = ends.length / 2;
        if (got.length != m + 1) return got.length + " crossings instead of " + (m + 1);
        if (!got[0].equals("1") || !got[m].equals("1")) return "the route does not start and end at 1";
        Set<Long> streets = new HashSet<>();
        for (int i = 0; i < ends.length; i += 2) streets.add(key(ends[i], ends[i + 1]));
        for (int i = 0; i < m; i++) {
            if (!streets.remove(key(Integer.parseInt(got[i]), Integer.parseInt(got[i + 1])))) {
                return "no unused street from " + got[i] + " to " + got[i + 1];
            }
        }
        return null;
    }

    static void expect(boolean possible, int n, int... ends) throws Exception {
        valid(n, ends);
        int m = ends.length / 2;
        if (m <= 18 && n < 63 && solvable(ends) != possible) throw new IllegalStateException("bad expected value");
        if (m > streetLimit) return;
        StringBuilder text = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String[] got = run(text.toString()).trim().split("\\s+");
        String problem;
        if (possible) problem = wrong(ends, got);
        else problem = got.length == 1 && got[0].equals("IMPOSSIBLE") ? null : "IMPOSSIBLE expected";
        if (problem != null) {
            String shown = m <= 30 ? Arrays.toString(ends) + " " + String.join(" ", got) : "m = " + m;
            throw new AssertionError("n = " + n + ", " + shown + ": " + problem);
        }
        cases++;
    }

    static void refuse(boolean possible, int n, int... ends) throws Exception {
        try {
            expect(possible, n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    /** Several round trips of `length` crossings each. Every trip starts at a crossing that is in use already. */
    static int[] trips(int n, int m, int length, Random r) {
        int[] ends = new int[2 * m], known = new int[m + 1];
        Set<Long> streets = new HashSet<>();
        int used = 0, size = 1;
        known[0] = 1;
        while (used < m) {
            int k = m - used < 2 * length ? m - used : length;
            int[] trip = new int[k];
            boolean ok = true;
            Set<Integer> members = new HashSet<>();
            for (int i = 0; i < k; i++) {
                trip[i] = i == 0 ? known[r.nextInt(size)] : 1 + r.nextInt(n);
                ok &= members.add(trip[i]);
            }
            for (int i = 0; i < k && ok; i++) ok = !streets.contains(key(trip[i], trip[(i + 1) % k]));
            if (!ok) continue;
            for (int i = 0; i < k; i++) {
                ends[2 * used] = trip[i];
                ends[2 * used + 1] = trip[(i + 1) % k];
                streets.add(key(trip[i], trip[(i + 1) % k]));
                used++;
                if (i > 0) known[size++] = trip[i];
            }
        }
        for (int i = m - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            for (int k = 0; k < 2; k++) {
                int t = ends[2 * i + k];
                ends[2 * i + k] = ends[2 * j + k];
                ends[2 * j + k] = t;
            }
        }
        return ends;
    }

    static int[] ring(int first, int n) {
        int[] ends = new int[2 * n];
        for (int i = 0; i < n; i++) {
            ends[2 * i] = first + i;
            ends[2 * i + 1] = first + (i + 1) % n;
        }
        return ends;
    }

    static int[] join(int[] a, int... b) {
        int[] all = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, all, a.length, b.length);
        return all;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("extend")) streetLimit = 18;
            if (m.getName().equals("firstOpen")) streetLimit = 20_000;
        }
        refuse(false, 1, 1, 1);
        refuse(false, 2);
        refuse(true, 3, 1, 2, 2, 1);
        refuse(false, 3, 1, 4);
        refuse(true, 2, 1, 2);                              // wrong expected value
        refuse(false, 3, 1, 2, 2, 3, 3, 1);
        if (wrong(new int[] {1, 2, 2, 3, 3, 1}, "1 2 1 2".split(" ")) == null) throw new AssertionError("bad route accepted");

        // Examples, dry runs, edge cases
        expect(true, 6, 1, 2, 1, 3, 2, 3, 2, 4, 2, 6, 3, 5, 3, 6, 4, 5);
        expect(true, 7, 4, 6, 6, 7, 7, 4, 2, 4, 4, 5, 5, 2, 1, 2, 2, 3, 3, 1);
        expect(false, 6, 1, 2, 2, 3, 3, 1, 4, 5, 5, 6, 6, 4);
        expect(false, 2, 1, 2);
        expect(false, 4, 2, 3, 3, 4, 2, 4);
        expect(true, 3, 1, 2, 2, 3, 3, 1);
        expect(true, 5, 1, 2, 2, 3, 3, 1);
        expect(false, 4, 1, 2, 2, 3, 3, 4, 4, 1, 1, 3);
        expect(false, 4, 1, 3, 1, 2, 2, 3, 3, 4, 4, 1);
        // The official CSES tests stored with this site
        expect(true, 10, 9, 10, 8, 6, 8, 5, 1, 7, 2, 8, 3, 8, 3, 1, 6, 3, 10, 3, 8, 9, 3, 5, 10, 2, 5, 9, 7, 8, 9, 3, 5, 10);
        expect(true, 10, 5, 2, 3, 9, 10, 5, 2, 4, 10, 2, 5, 8, 8, 10, 7, 3, 4, 3, 3, 8, 2, 7, 1, 10, 8, 1, 6, 3, 3, 5, 4, 6, 5, 4, 9, 5);
        expect(true, 10, 8, 9, 9, 6, 6, 7, 7, 8, 1, 10, 7, 9, 5, 4, 10, 7, 2, 1, 1, 5, 9, 2, 5, 7, 7, 1, 7, 2, 4, 7, 2, 5);
        expect(false, 10, 3, 2, 1, 5, 6, 4, 5, 6, 2, 4, 5, 3, 6, 2, 10, 7, 4, 5, 3, 6, 2, 1, 8, 9, 7, 8, 9, 10, 4, 1, 1, 3);
        expect(false, 10, 1, 5, 1, 6, 7, 4, 6, 7, 3, 1, 7, 1, 5, 4, 2, 9, 5, 10, 10, 7, 9, 3, 8, 6, 7, 8, 8, 2, 4, 9, 4, 8, 9, 8, 6, 5);

        Random r = new Random(44);
        for (int t = 0; t < 3000; t++) {
            int n = 2 + r.nextInt(5), all = n * (n - 1) / 2, m = 1 + r.nextInt(Math.min(all, 9));
            int[] ends = new int[2 * m];
            Set<Long> streets = new HashSet<>();
            for (int i = 0; i < m; ) {
                int a = 1 + r.nextInt(n), b = 1 + r.nextInt(n);
                if (a == b || !streets.add(key(a, b))) continue;
                ends[2 * i] = a;
                ends[2 * i + 1] = b;
                i++;
            }
            expect(solvable(ends), n, ends);
        }
        for (int t = 0; t < 300; t++) {
            int m = 3 + r.nextInt(7);
            expect(true, 8, trips(8, m, 3, r));
        }
        expect(true, 1_000, trips(1_000, 2_000, 3, r));
        expect(true, 1_000, trips(1_000, 2_000, 50, r));
        // The largest inputs
        int n = 100_000, m = 200_000;
        expect(true, n, ring(1, n));
        expect(false, n, ring(2, n - 1));
        expect(true, n, trips(n, m, 3, r));
        expect(true, n, trips(n, m, 1_000, r));
        expect(false, n, join(trips(n - 3, m - 3, 4, r), ring(n - 2, 3)));
        int[] path = Arrays.copyOf(ring(1, n), 2 * n - 2);
        expect(false, n, path);
        int[] wheel = new int[6 * 49_999];                  // 49,999 round trips of three streets, all through crossing 1
        for (int i = 0; i < 49_999; i++) {
            int a = 2 + 2 * i;
            System.arraycopy(new int[] {1, a, a, a + 1, a + 1, 1}, 0, wheel, 6 * i, 6);
        }
        expect(true, 99_999, wheel);
        int size = 631, at = 0;                             // a street between every two of 631 crossings
        int[] full = new int[size * (size - 1)];
        for (int a = 1; a <= size; a++) {
            for (int b = a + 1; b <= size; b++) {
                full[at++] = a;
                full[at++] = b;
            }
        }
        expect(true, size, full);
        System.out.println("PASS " + cases + " cases");
    }
}
