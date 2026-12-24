import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Grid Paths II page (run by `npm run problems:verify`).
 * Small grids: the reference fills the whole table. Large grids: it groups the paths by the LAST trap instead of the
 * first one, and builds the inverses upwards from smaller ones. Both are compared where both can run.
 * Slow rungs: the program that walks every path (method "walk") only gets n <= 10, the one that fills the grid row by
 * row (method "fillRows") only gets n <= 2000. The recommended one gets every case, also n = 10^6 with 1000 traps.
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

    /** The program must print exactly one number, spaces and line ends do not matter. */
    static void compare(String input, long want) throws Exception {
        String got = run(input).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("expected " + want + " but got " + got + (input.length() < 500 ? " for\n" + input : ""));
        }
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    interface Case {
        void run() throws Exception;
    }

    /** The guard must refuse this case. */
    static void refuse(Case invalid) throws Exception {
        try {
            invalid.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static final long MOD = 1_000_000_007;

    static final int MOST = 1_000_000;
    static long[] fact = new long[2 * MOST + 1], inverse = new long[2 * MOST + 1];
    static boolean walks, rows;

    static long paths(int down, int right) {
        return down < 0 || right < 0 ? 0 : fact[down + right] * inverse[down] % MOD * inverse[right] % MOD;
    }

    static long byTable(int n, int[][] trap) {
        boolean[][] blocked = new boolean[n + 1][n + 1];
        for (int[] t : trap) blocked[t[0]][t[1]] = true;
        long[][] ways = new long[n + 1][n + 1];
        for (int y = 1; y <= n; y++) {
            for (int x = 1; x <= n; x++) {
                if (!blocked[y][x]) ways[y][x] = y + x == 2 ? 1 : (ways[y - 1][x] + ways[y][x - 1]) % MOD;
            }
        }
        return ways[n][n];
    }

    static long byLastTrap(int n, int[][] trap) {
        List<int[]> stops = new ArrayList<>(List.of(trap));
        stops.add(new int[] {1, 1});
        stops.sort((a, b) -> Integer.compare(b[0] + b[1], a[0] + a[1]));    // nearest to the target first
        long[] rest = new long[stops.size()];                   // ways from the stop to the target, no trap on the way
        for (int i = 0; i < rest.length; i++) {
            int[] s = stops.get(i);
            long ways = paths(n - s[0], n - s[1]);
            for (int j = 0; j < i; j++) {
                int[] t = stops.get(j);
                ways = (ways + (MOD - rest[j]) * paths(t[0] - s[0], t[1] - s[1])) % MOD;
            }
            rest[i] = ways;
        }
        return rest[rest.length - 1];
    }

    static void check(int n, int[]... trap) throws Exception {
        int m = trap.length;
        if (n < 1 || n > MOST || m < 1 || m > 1000) throw new IllegalStateException("bad size");
        Set<Long> seen = new HashSet<>();
        for (int[] t : trap) {
            if (t[0] < 1 || t[0] > n || t[1] < 1 || t[1] > n) throw new IllegalStateException("outside the grid");
            if (t[0] + t[1] == 2 || t[0] + t[1] == 2 * n) throw new IllegalStateException("trap on the start or the target");
            if (!seen.add(t[0] * 10_000_000L + t[1])) throw new IllegalStateException("two traps in one square");
        }
        if (walks && n > 10 || rows && n > 2000) return;
        long want = byLastTrap(n, trap);
        if (n <= 700 && want != byTable(n, trap)) throw new IllegalStateException("the reference is wrong");
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int[] t : trap) in.append(t[0]).append(' ').append(t[1]).append('\n');
        compare(in.toString(), want);
    }

    static void expect(long want, int n, int[]... trap) throws Exception {
        if (byLastTrap(n, trap) != want) throw new IllegalStateException("bad expected value, it is " + byLastTrap(n, trap));
        check(n, trap);
    }

    static int[] at(int y, int x) {
        return new int[] {y, x};
    }

    /** m different traps with rows and columns from low to low + size - 1. */
    static int[][] random(Random random, int n, int m, int low, int size) {
        Set<Long> seen = new HashSet<>();
        int[][] trap = new int[m][];
        for (int i = 0; i < m; ) {
            int y = low + random.nextInt(size), x = low + random.nextInt(size);
            if (y + x == 2 || y + x == 2 * n || !seen.add(y * 10_000_000L + x)) continue;
            trap[i++] = at(y, x);
        }
        return trap;
    }

    public static void main(String[] args) throws Exception {
        walks = has("walk");
        rows = has("fillRows");
        fact[0] = 1;
        inverse[0] = 1;
        for (int i = 1; i < fact.length; i++) fact[i] = fact[i - 1] * i % MOD;
        long[] single = new long[fact.length];                  // the inverse of i itself, from smaller ones
        for (int i = 1; i < fact.length; i++) {
            single[i] = i == 1 ? 1 : (MOD - MOD / i) * single[(int) (MOD % i)] % MOD;
            inverse[i] = inverse[i - 1] * single[i] % MOD;
        }
        refuse(() -> check(3));
        refuse(() -> check(3, at(1, 1)));
        refuse(() -> check(3, at(3, 3)));
        refuse(() -> check(3, at(4, 1)));
        refuse(() -> check(3, at(2, 2), at(2, 2)));
        refuse(() -> check(1, at(1, 1)));
        refuse(() -> check(MOST + 1, at(2, 2)));

        // Examples, dry runs and edge cases of the page
        expect(2, 3, at(2, 2));
        expect(2, 4, at(3, 3), at(2, 2), at(2, 4));
        expect(1, 2, at(1, 2));
        expect(0, 2, at(1, 2), at(2, 1));
        expect(0, 4, at(1, 4), at(2, 3), at(3, 2), at(4, 1));
        expect(5, 4, at(2, 2), at(2, 3));
        expect(10, 4, at(1, 2));
        int[][] wall = new int[999][];
        for (int i = 0; i < wall.length; i++) wall[i] = at(i + 2, i + 2);
        check(1000, Arrays.copyOf(wall, 998));
        check(MOST, wall);
        check(MOST, at(500_000, 500_000));
        check(MOST, at(1, MOST), at(MOST, 1));
        expect(0, MOST, at(1, 2), at(2, 1));

        Random random = new Random(1078);
        for (int round = 0; round < 250; round++) {
            int n = 2 + random.nextInt(round < 150 ? 7 : 30);
            int[][] trap = random(random, n, 1 + random.nextInt(Math.min(n * n - 2, round % 2 == 0 ? n : 2 * n)), 1, n);
            check(n, trap);
        }
        for (int round = 0; round < 6; round++) check(300 + random.nextInt(400), random(random, 300, 1 + random.nextInt(1000), 1, 300));
        check(2000, random(random, 2000, 1000, 1, 2000));
        for (int round = 0; round < 4; round++) check(MOST, random(random, MOST, 1000, 1, MOST));
        check(MOST, random(random, MOST, 1000, 1, 40));         // many traps near the start
        check(MOST, random(random, MOST, 1000, MOST - 39, 40)); // and near the target
        int[][] line = new int[1000][];                         // each trap can reach all later ones
        for (int i = 0; i < 1000; i++) line[i] = at(1000 * (i + 1) - 500, 1000 * (i + 1) - 300);
        List<int[]> mixed = new ArrayList<>(List.of(line));
        Collections.shuffle(mixed, random);
        check(MOST, mixed.toArray(new int[0][]));
        System.out.println("PASS " + cases + " cases");
    }
}
