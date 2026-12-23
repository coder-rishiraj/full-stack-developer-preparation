import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Building Teams page (run by `npm run problems:verify`).
 * Many outputs are correct, so the tests check the output: one 1 or 2 for each pupil, and no two friends with the
 * same number. "IMPOSSIBLE" must appear exactly when no split exists. For small inputs that is decided by an
 * independent search for a closed walk of odd length; large inputs are built so that the answer is known.
 * Slow rungs: the program with "tryAllSplits" gets n up to 16 (it needs up to 2^n splits). The one with
 * "forceInRounds" gets inputs with n * m up to 10 million, since it may need n rounds over m friendships.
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
        return buf.toString("US-ASCII").trim();
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static long key(int a, int b) {
        return (long) Math.min(a, b) << 32 | Math.max(a, b);
    }

    static void validate(int n, int[][] friends) {
        if (n < 1 || n > 100_000 || friends.length < 1 || friends.length > 200_000) {
            throw new IllegalStateException("bad size: n = " + n + ", m = " + friends.length);
        }
        Set<Long> known = new HashSet<>();
        for (int[] f : friends) {
            if (f[0] < 1 || f[1] < 1 || f[0] > n || f[1] > n || f[0] == f[1]) throw new IllegalStateException("bad friendship");
            if (!known.add(key(f[0], f[1]))) throw new IllegalStateException("a friendship is given twice");
        }
    }

    /**
     * Independent: odd[i][j] says that a walk with an odd number of steps leads from i to j, even[i][j] the same
     * for an even number. A split exists exactly when no pupil has an odd walk back to themselves.
     */
    static boolean splitExists(int n, int[][] friends) {
        boolean[][] odd = new boolean[n + 1][n + 1], even = new boolean[n + 1][n + 1];
        for (int i = 1; i <= n; i++) even[i][i] = true;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int[] f : friends) {
                for (int i = 1; i <= n; i++) {
                    for (int turn = 0; turn < 2; turn++) {
                        int a = f[turn], b = f[1 - turn];
                        if (even[i][a] && !odd[i][b]) changed = odd[i][b] = true;
                        if (odd[i][a] && !even[i][b]) changed = even[i][b] = true;
                    }
                }
            }
        }
        for (int i = 1; i <= n; i++) if (odd[i][i]) return false;
        return true;
    }

    static void check(int n, int[][] friends, boolean possible) throws Exception {
        validate(n, friends);
        if (n <= 40 && splitExists(n, friends) != possible) throw new IllegalStateException("wrong expectation");
        if (has("tryAllSplits") && n > 16) return;
        if (has("forceInRounds") && (long) n * friends.length > 10_000_000) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(friends.length).append('\n');
        for (int[] f : friends) in.append(f[0]).append(' ').append(f[1]).append('\n');
        judge(n, friends, possible, run(in.toString()));
        cases++;
    }

    static void judge(int n, int[][] friends, boolean possible, String output) {
        if (output.equals("IMPOSSIBLE") || !possible) {
            if (possible || !output.equals("IMPOSSIBLE")) throw new AssertionError("n = " + n + ": possible = " + possible + ", but the output starts with " + output.substring(0, Math.min(30, output.length())));
            return;
        }
        StringTokenizer st = new StringTokenizer(output);
        if (st.countTokens() != n) throw new AssertionError("n = " + n + ": not exactly n numbers");
        int[] team = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            String t = st.nextToken();
            if (!t.equals("1") && !t.equals("2")) throw new AssertionError("not a team: " + t);
            team[i] = Integer.parseInt(t);
        }
        for (int[] f : friends) {
            if (team[f[0]] == team[f[1]]) throw new AssertionError("the friends " + f[0] + " and " + f[1] + " are in one team");
        }
    }

    static void rejectsInput(int n, int[][] friends) {
        try {
            validate(n, friends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void rejectsOutput(int n, int[][] friends, boolean possible, String output) {
        try {
            judge(n, friends, possible, output);
        } catch (AssertionError e) {
            return;
        }
        throw new IllegalStateException("a wrong output was accepted: " + output);
    }

    static int[][] randomFriends(Random rnd, int n, int m, boolean twoSides) {
        Set<Long> known = new HashSet<>();
        List<int[]> friends = new ArrayList<>();
        while (friends.size() < m) {
            int a = 1 + rnd.nextInt(n), b = 1 + rnd.nextInt(n);
            if (a == b || twoSides && (a * 7L % 11 % 2 == b * 7L % 11 % 2)) continue;
            if (known.add(key(a, b))) friends.add(new int[] {a, b});
        }
        return friends.toArray(new int[0][]);
    }

    public static void main(String[] args) throws Exception {
        int[][] example = {{1, 2}, {1, 3}, {4, 5}};
        int[][] triangle = {{1, 2}, {2, 3}, {3, 1}};
        check(5, example, true);                                                             // the CSES example
        check(3, triangle, false);
        check(6, new int[][] {{3, 4}, {2, 3}, {1, 2}, {4, 1}, {5, 6}}, true);                // the dry run
        check(5, new int[][] {{1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 1}}, false);               // the ring of five
        // Edge cases of sections 3 and 7
        check(2, new int[][] {{1, 2}}, true);
        check(4, new int[][] {{2, 3}}, true);
        check(5, new int[][] {{1, 2}, {3, 4}, {4, 5}, {5, 3}}, false);
        check(5, new int[][] {{5, 1}, {5, 2}, {5, 3}, {5, 4}}, true);
        check(4, new int[][] {{1, 3}, {2, 4}, {1, 2}}, true);

        rejectsInput(2, new int[][] {{1, 1}});
        rejectsInput(3, new int[][] {{1, 2}, {2, 1}});
        rejectsInput(3, new int[][] {{0, 2}});
        rejectsInput(3, new int[0][]);
        rejectsOutput(5, example, true, "IMPOSSIBLE");
        rejectsOutput(5, example, true, "1 2 2 1 1");
        rejectsOutput(5, example, true, "1 2 2 1");
        rejectsOutput(5, example, true, "1 2 2 1 3");
        rejectsOutput(3, triangle, false, "1 2 1");

        Random rnd = new Random(29);
        int no = 0;
        for (int t = 0; t < 600; t++) {
            int n = 2 + rnd.nextInt(t < 400 ? 9 : 25);
            int most = Math.min(n * (n - 1) / 2, n + 1);
            int[][] friends = randomFriends(rnd, n, 1 + rnd.nextInt(most), false);
            boolean possible = splitExists(n, friends);
            if (!possible) no++;
            check(n, friends, possible);
        }
        if (no < 100 || no > 500) throw new IllegalStateException("the random cases are one-sided: " + no);

        // Rings of 3,000 (possible) and 2,999 (impossible) pupils, friendships in an unlucky order
        for (int n : new int[] {3_000, 2_999}) {
            int[][] ring = new int[n][];
            for (int i = 0; i < n; i++) ring[n - 1 - i] = new int[] {i + 1, (i + 1) % n + 1};
            check(n, ring, n % 2 == 0);
        }
        // Large
        int n = 100_000;
        int[][] chain = new int[n - 1][];
        for (int i = 0; i < n - 1; i++) chain[i] = new int[] {i + 1, i + 2};
        check(n, chain, true);
        for (int size : new int[] {n, n - 1}) {
            int[][] ring = new int[size][];
            for (int i = 0; i < size; i++) ring[size - 1 - i] = new int[] {i + 1, (i + 1) % size + 1};
            check(n, ring, size % 2 == 0);
        }
        check(n, randomFriends(rnd, n, 200_000, true), true);
        check(n, new int[][] {{n - 1, n}}, true);
        int[][] ends = randomFriends(rnd, n - 3, 199_997, true);
        int[][] late = java.util.Arrays.copyOf(ends, 200_000);                               // a triangle at the very end
        late[199_997] = new int[] {n - 2, n - 1};
        late[199_998] = new int[] {n - 1, n};
        late[199_999] = new int[] {n, n - 2};
        check(n, late, false);
        System.out.println("PASS " + cases + " cases");
    }
}
