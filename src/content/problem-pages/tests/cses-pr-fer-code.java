import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.StringTokenizer;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Prüfer Code page (run by `npm run problems:verify`).
 * The edges may be printed in any order and direction, so no fixed text is expected. The checker
 * makes sure that the printed edges form a tree, and then writes the code of that tree again, by the
 * rule of the statement. The result must be the input. For small n this second step removes leaf after
 * leaf literally; for large n it uses a heap.
 * Slow programs: the one that searches the rest of the code (method "occursFrom", up to n^3 steps) gets
 * n up to 300, and the one that starts the search for the smallest leaf at 1 every time (method
 * "searchLeaf", up to n^2 / 2 looks) gets n up to 5000.
 */
class Tests {
    static int cases = 0;
    static final Random random = new Random(1134);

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

    /** The code of a tree, as the statement defines it; neighbours[v] holds the neighbours of v. */
    static int[] encodeLiterally(int n, List<TreeSet<Integer>> neighbours) {
        int[] code = new int[n - 2];
        for (int i = 0; i < n - 2; i++) {
            int leaf = 1;
            while (neighbours.get(leaf).size() != 1) leaf++;
            int only = neighbours.get(leaf).first();
            code[i] = only;
            neighbours.get(leaf).clear();
            neighbours.get(only).remove(leaf);
        }
        return code;
    }

    /** The same with a heap; xor[v] is the xor of the neighbours that are left, so a leaf's xor is its neighbour. */
    static int[] encodeFast(int n, int[] degree, int[] xor) {
        int[] code = new int[n - 2];
        PriorityQueue<Integer> leaves = new PriorityQueue<>();
        for (int v = 1; v <= n; v++) if (degree[v] == 1) leaves.add(v);
        for (int i = 0; i < n - 2; i++) {
            int leaf = leaves.poll(), only = xor[leaf];
            code[i] = only;
            xor[only] ^= leaf;
            if (--degree[only] == 1) leaves.add(only);
        }
        return code;
    }

    static int find(int[] parent, int v) {
        while (parent[v] != v) v = parent[v] = parent[parent[v]];
        return v;
    }

    /** Null if the output is the tree with this code, otherwise what is wrong. */
    static String problem(int n, int[] code, String output) {
        StringTokenizer st = new StringTokenizer(output);
        if (st.countTokens() != 2 * (n - 1)) return st.countTokens() + " numbers instead of " + 2 * (n - 1);
        int[] parent = new int[n + 1], degree = new int[n + 1], xor = new int[n + 1];
        List<TreeSet<Integer>> neighbours = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            parent[v] = v;
            if (n <= 50) neighbours.add(new TreeSet<>());
        }
        for (int e = 0; e < n - 1; e++) {
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            if (a < 1 || a > n || b < 1 || b > n) return "edge " + a + " " + b + " leaves the range";
            int ra = find(parent, a), rb = find(parent, b);
            if (ra == rb) return "edge " + a + " " + b + " closes a cycle";
            parent[ra] = rb;
            degree[a]++;
            degree[b]++;
            xor[a] ^= b;
            xor[b] ^= a;
            if (n <= 50) {
                neighbours.get(a).add(b);
                neighbours.get(b).add(a);
            }
        }
        int[] again = n <= 50 ? encodeLiterally(n, neighbours) : encodeFast(n, degree, xor);
        for (int i = 0; i < n - 2; i++) {
            if (again[i] != code[i]) return "the code of the printed tree has " + again[i] + " at index " + i + ", not " + code[i];
        }
        return null;
    }

    static void validate(int n, int[] code) {
        if (n < 3 || n > 200_000 || code.length != n - 2) throw new IllegalStateException("bad test case: n = " + n + ", length " + code.length);
        for (int v : code) if (v < 1 || v > n) throw new IllegalStateException("bad test case: label " + v);
    }

    static void check(int n, int... code) throws Exception {
        validate(n, code);
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int v : code) in.append(v).append(' ');
        String wrong = problem(n, code, run(in.append('\n').toString()));
        if (wrong != null) throw new AssertionError("n = " + n + (n <= 50 ? ", code " + java.util.Arrays.toString(code) : "") + ": " + wrong);
        cases++;
    }

    static void rejects(int n, int[] code, String output) {
        if (problem(n, code, output) == null) throw new IllegalStateException("the checker accepted: " + output);
    }

    static void refuses(int n, int... code) {
        try {
            validate(n, code);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was not refused: n = " + n);
    }

    static int[] shape(int kind, int n) {
        int[] code = new int[n - 2];
        for (int i = 0; i < n - 2; i++) {
            code[i] = switch (kind) {
                case 0 -> n;                                  // star around n
                case 1 -> 1;                                  // star around 1
                case 2 -> i + 2;                              // path 1, 2, …, n
                case 3 -> n - 2 - i;                          // path n - 1, n - 2, …, 1, n
                case 4 -> i < n / 3 ? n : (i - n / 3) % (n / 3) + 1;   // small labels, needed late
                case 5 -> i < n / 2 ? n : 1 + random.nextInt(n);
                default -> 1 + random.nextInt(n);
            };
        }
        return code;
    }

    public static void main(String[] args) throws Exception {
        // The checker accepts another order and direction, and nothing else
        int[] example = {2, 2, 4};
        if (problem(5, example, "5 4\n4 2\n3 2\n2 1\n") != null) throw new IllegalStateException("another order must be accepted");
        rejects(5, example, "1 2\n2 3\n2 4\n");
        rejects(5, example, "1 2\n2 3\n2 4\n4 2\n");
        rejects(5, example, "1 2\n2 3\n2 4\n2 5\n");
        rejects(5, example, "1 2\n2 3\n2 4\n4 6\n");
        refuses(2);
        refuses(5, 2, 2);
        refuses(4, 0, 1);
        refuses(4, 1, 5);
        refuses(200_001, new int[199_999]);

        // Examples, dry runs, edge cases and the inputs of section 11
        check(5, 2, 2, 4);
        check(7, 3, 2, 1, 4, 6);
        check(3, 1);
        check(3, 2);
        check(3, 3);
        check(5, 5, 5, 5);
        check(5, 1, 1, 1);
        check(6, 2, 3, 4, 5);
        check(6, 4, 3, 2, 1);
        check(6, 5, 5, 2, 2);
        check(6, 6, 6, 1, 2);
        // Every code for n = 3, …, 6: n^(n - 2) of them
        for (int n = 3; n <= 6; n++) {
            int count = (int) Math.pow(n, n - 2);
            for (int c = 0; c < count; c++) {
                int[] code = new int[n - 2];
                for (int i = 0, rest = c; i < n - 2; i++, rest /= n) code[i] = 1 + rest % n;
                check(n, code);
            }
        }
        for (int round = 0; round < 400; round++) check(7 + round % 60, shape(6, 7 + round % 60));
        for (int kind = 0; kind <= 6; kind++) check(300, shape(kind, 300));
        if (!has("occursFrom")) {
            for (int kind = 0; kind <= 6; kind++) check(5000, shape(kind, 5000));
            if (!has("searchLeaf")) for (int kind = 0; kind <= 6; kind++) check(200_000, shape(kind, 200_000));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
