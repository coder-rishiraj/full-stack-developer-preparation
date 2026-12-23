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
 * Tests for every "public class Main" on the Building Roads page (run by `npm run problems:verify`).
 * Many outputs are correct, so the tests check the output: the number k must be (number of groups) - 1, there
 * must be exactly k roads between two different cities, no road may exist already or be built twice, and all
 * cities must be connected afterwards. The number of groups comes from a reachability table (Warshall) for
 * small inputs, and from relabelling the smaller group for large ones. For up to 5 cities the minimum itself is
 * confirmed by trying every set of new roads.
 * Slow rung: the program with "firstUnreached" searches the whole map once per new road. It gets only inputs
 * with (new roads + 1) * (n + m) up to 5 million. The others also run on 100,000 cities.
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

    static void validate(int n, int[][] roads) {
        if (n < 1 || n > 100_000 || roads.length < 1 || roads.length > 200_000) {
            throw new IllegalStateException("bad size: n = " + n + ", m = " + roads.length);
        }
        Set<Long> known = new HashSet<>();
        for (int[] r : roads) {
            if (r[0] < 1 || r[1] < 1 || r[0] > n || r[1] > n || r[0] == r[1]) throw new IllegalStateException("bad road");
            if (!known.add(key(r[0], r[1]))) throw new IllegalStateException("a road is given twice");
        }
    }

    static long key(int a, int b) {
        return (long) Math.min(a, b) << 32 | Math.max(a, b);
    }

    /** Number of groups, from a table that says which city reaches which one. */
    static int groupsByTable(int n, int[][] roads) {
        boolean[][] reach = new boolean[n + 1][n + 1];
        for (int i = 1; i <= n; i++) reach[i][i] = true;
        for (int[] r : roads) reach[r[0]][r[1]] = reach[r[1]][r[0]] = true;
        for (int k = 1; k <= n; k++) {
            for (int i = 1; i <= n; i++) {
                if (!reach[i][k]) continue;
                for (int j = 1; j <= n; j++) reach[i][j] |= reach[k][j];
            }
        }
        int groups = 0;
        for (int i = 1; i <= n; i++) {
            boolean first = true;
            for (int j = 1; j < i; j++) first &= !reach[i][j];
            if (first) groups++;
        }
        return groups;
    }

    /** Number of groups for large inputs: member lists, the smaller group is renamed. */
    static int groupsByLists(int n, List<int[]> roads) {
        int[] name = new int[n + 1];
        List<List<Integer>> members = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            name[i] = i;
            members.add(new ArrayList<>(List.of(i)));
        }
        int groups = n;
        for (int[] r : roads) {
            int a = name[r[0]], b = name[r[1]];
            if (a == b) continue;
            if (members.get(a).size() < members.get(b).size()) {
                int t = a;
                a = b;
                b = t;
            }
            for (int city : members.get(b)) name[city] = a;
            members.get(a).addAll(members.get(b));
            members.get(b).clear();
            groups--;
        }
        return groups;
    }

    static void check(int n, int[][] roads) throws Exception {
        validate(n, roads);
        int groups = groupsByLists(n, List.of(roads));
        if (n <= 40 && groupsByTable(n, roads) != groups) throw new IllegalStateException("the two counts differ");
        if (has("firstUnreached") && (long) groups * (n + roads.length) > 5_000_000) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(roads.length).append('\n');
        for (int[] r : roads) in.append(r[0]).append(' ').append(r[1]).append('\n');
        judge(n, roads, groups, run(in.toString()));
        cases++;
    }

    static void judge(int n, int[][] roads, int groups, String output) {
        StringTokenizer st = new StringTokenizer(output);
        int k = Integer.parseInt(st.nextToken());
        if (k != groups - 1) throw new AssertionError("n = " + n + ": expected k = " + (groups - 1) + ", got " + k);
        if (st.countTokens() != 2 * k) throw new AssertionError("n = " + n + ": not exactly k roads");
        Set<Long> known = new HashSet<>();
        List<int[]> all = new ArrayList<>();
        for (int[] r : roads) {
            known.add(key(r[0], r[1]));
            all.add(r);
        }
        for (int i = 0; i < k; i++) {
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            if (a < 1 || b < 1 || a > n || b > n || a == b) throw new AssertionError("bad road " + a + " " + b);
            if (!known.add(key(a, b))) throw new AssertionError("the road " + a + " " + b + " exists already");
            all.add(new int[] {a, b});
        }
        if (groupsByLists(n, all) != 1) throw new AssertionError("n = " + n + ": the cities are not connected");
    }

    /** The smallest number of extra roads, found by trying every set of new roads (n up to 5). */
    static int smallest(int n, int[][] roads) {
        List<int[]> pairs = new ArrayList<>();
        for (int a = 1; a <= n; a++) for (int b = a + 1; b <= n; b++) pairs.add(new int[] {a, b});
        int best = n;
        for (int set = 0; set < 1 << pairs.size(); set++) {
            if (Integer.bitCount(set) >= best) continue;
            List<int[]> all = new ArrayList<>(List.of(roads));
            for (int i = 0; i < pairs.size(); i++) if ((set >> i & 1) == 1) all.add(pairs.get(i));
            if (groupsByLists(n, all) == 1) best = Integer.bitCount(set);
        }
        return best;
    }

    static void rejectsInput(int n, int[][] roads) throws Exception {
        try {
            validate(n, roads);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void rejectsOutput(int n, int[][] roads, String output) {
        try {
            judge(n, roads, groupsByTable(n, roads), output);
        } catch (AssertionError e) {
            return;
        }
        throw new IllegalStateException("a wrong output was accepted: " + output);
    }

    static int[][] randomRoads(Random rnd, int n, int m) {
        Set<Long> known = new HashSet<>();
        List<int[]> roads = new ArrayList<>();
        while (roads.size() < m) {
            int a = 1 + rnd.nextInt(n), b = 1 + rnd.nextInt(n);
            if (a != b && known.add(key(a, b))) roads.add(new int[] {a, b});
        }
        return roads.toArray(new int[0][]);
    }

    public static void main(String[] args) throws Exception {
        int[][] two = {{1, 2}, {3, 4}};
        check(4, two);                                                    // the CSES example
        check(7, new int[][] {{1, 4}, {4, 6}, {6, 1}, {2, 5}});           // the dry run
        // Edge cases of sections 3 and 7
        check(2, new int[][] {{1, 2}});
        check(5, new int[][] {{4, 5}});
        check(4, new int[][] {{1, 2}, {2, 3}, {3, 1}});
        check(4, new int[][] {{2, 3}, {3, 4}, {4, 2}});
        check(5, new int[][] {{5, 4}, {4, 3}, {3, 2}, {2, 1}});

        // The checks must refuse bad inputs and bad outputs
        rejectsInput(1, new int[][] {{1, 1}});
        rejectsInput(3, new int[][] {{1, 2}, {2, 1}});
        rejectsInput(3, new int[][] {{1, 4}});
        rejectsInput(3, new int[0][]);
        rejectsOutput(4, two, "0");
        rejectsOutput(4, two, "2\n2 3\n1 4");
        rejectsOutput(4, two, "1\n1 2");
        rejectsOutput(4, two, "1\n2 2");
        rejectsOutput(4, two, "1\n2 5");
        rejectsOutput(4, two, "1");
        rejectsOutput(7, new int[][] {{1, 4}, {4, 6}, {6, 1}, {2, 5}}, "3\n1 2\n1 5\n3 7");

        Random rnd = new Random(29);
        for (int t = 0; t < 400; t++) {
            int n = 2 + rnd.nextInt(t < 200 ? 4 : 30);
            int[][] roads = randomRoads(rnd, n, 1 + rnd.nextInt(Math.min(n * (n - 1) / 2, n + 3)));
            if (n <= 5 && smallest(n, roads) != groupsByTable(n, roads) - 1) throw new IllegalStateException("groups - 1 is not the minimum");
            check(n, roads);
        }

        // Large: a chain in order and shuffled, one road only, triangles, a random map, a star
        int n = 100_000;
        int[][] chain = new int[n - 1][];
        for (int i = 0; i < n - 1; i++) chain[i] = new int[] {i + 1, i + 2};
        check(n, chain);
        int[] names = new int[n + 1];
        for (int i = 1; i <= n; i++) names[i] = i;
        for (int i = n; i > 1; i--) {
            int j = 1 + rnd.nextInt(i), h = names[i];
            names[i] = names[j];
            names[j] = h;
        }
        int[][] mixed = new int[n - 1][];
        for (int i = 0; i < n - 1; i++) mixed[i] = new int[] {names[i + 1], names[i + 2]};
        check(n, mixed);
        check(n, new int[][] {{n - 1, n}});
        int[][] triangles = new int[n / 3 * 3][];
        for (int i = 0; i + 2 < triangles.length; i += 3) {
            triangles[i] = new int[] {i + 1, i + 2};
            triangles[i + 1] = new int[] {i + 2, i + 3};
            triangles[i + 2] = new int[] {i + 3, i + 1};
        }
        check(n, triangles);
        check(n, randomRoads(rnd, n, 200_000));
        int[][] star = new int[n - 1][];
        for (int i = 0; i < n - 1; i++) star[i] = new int[] {n, i + 1};
        check(n, star);
        System.out.println("PASS " + cases + " cases");
    }
}
