import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Food Division page (run by `npm run problems:verify`).
 * The expected number comes from a breadth-first search that hands over single units and lets a child give
 * only what is on the plate (tiny inputs), from trying every flow over one edge (small ones), or it is known.
 * Slow rungs: the one with "tryEveryAmount" needs n * (range of the prefix sums) steps and gets at most
 * 20 million of them. The one with "tryPrefixSums" needs n * n steps and gets n up to 4,000. The others run
 * on n = 200,000 with prefix sums up to 10^11.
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

    static String shorten(String text) {
        return text.length() > 200 ? text.substring(0, 200) + "..." : text;
    }

    static void validate(int[] has, int[] wants) {
        if (has.length < 1 || has.length > 200_000 || has.length != wants.length) {
            throw new IllegalStateException("bad n: " + has.length + ", " + wants.length);
        }
        long sum = 0;
        for (int i = 0; i < has.length; i++) {
            if (has[i] < 0 || wants[i] < 0 || has[i] > 1_000_000 || wants[i] > 1_000_000) {
                throw new IllegalStateException("bad amount");
            }
            sum += has[i] - wants[i];
        }
        if (sum != 0) throw new IllegalStateException("the total is not correct");
    }

    static void check(long expected, int[] has, int[] wants) throws Exception {
        validate(has, wants);
        int n = has.length;
        long sum = 0, low = 0, high = 0;
        for (int i = 0; i < n; i++) {
            sum += has[i] - wants[i];
            low = Math.min(low, sum);
            high = Math.max(high, sum);
        }
        if (has("tryEveryAmount") && (high - low + 1) * n > 20_000_000) return;
        if (has("tryPrefixSums") && n > 4_000) return;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int[] row : new int[][] {has, wants}) {
            for (int value : row) in.append(value).append(' ');
            in.append('\n');
        }
        String got = run(in.toString());
        if (!got.equals(String.valueOf(expected))) {
            throw new AssertionError("expected " + expected + ", got " + got + " for\n" + shorten(in.toString()));
        }
        cases++;
    }

    static void refuse(int[] has, int[] wants) throws Exception {
        int before = cases;
        try {
            check(0, has, wants);
        } catch (IllegalStateException e) {
            cases = before;
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** Independent: the real game, one unit per step, only from a child who has some. */
    static int bySteps(int[] has, int[] wants) {
        int n = has.length;
        String goal = Arrays.toString(wants);
        Map<String, Integer> steps = new HashMap<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(has);
        steps.put(Arrays.toString(has), 0);
        while (!queue.isEmpty()) {
            int[] now = queue.poll();
            String key = Arrays.toString(now);
            if (key.equals(goal)) return steps.get(key);
            for (int i = 0; i < n; i++) {
                for (int to : new int[] {(i + 1) % n, (i + n - 1) % n}) {
                    if (now[i] == 0 || to == i) continue;
                    int[] next = now.clone();
                    next[i]--;
                    next[to]++;
                    if (steps.putIfAbsent(Arrays.toString(next), steps.get(key) + 1) == null) queue.add(next);
                }
            }
        }
        throw new IllegalStateException("the goal cannot be reached");
    }

    /** Independent: fix what the last child gives to the first one, and follow the units around the table. */
    static long byFlows(int[] has, int[] wants) {
        long reach = 0, best = Long.MAX_VALUE;
        for (int h : has) reach += h;
        for (long first = -reach; first <= reach; first++) {
            long flow = first, steps = 0;
            for (int i = 0; i < has.length; i++) {
                flow += has[i] - wants[i];
                steps += Math.abs(flow);
            }
            best = Math.min(best, steps);
        }
        return best;
    }

    static int[][] random(Random random, int n, int units) {
        int[][] rows = new int[2][n];
        for (int[] row : rows) for (int u = 0; u < units; u++) row[random.nextInt(n)]++;
        return rows;
    }

    public static void main(String[] args) throws Exception {
        refuse(new int[0], new int[0]);
        refuse(new int[] {1, 2}, new int[] {1, 1});
        refuse(new int[] {-1, 2}, new int[] {1, 0});
        refuse(new int[] {1_000_001}, new int[] {1_000_001});

        // Examples, dry runs, edge cases and mistakes on the page
        check(2, new int[] {3, 5, 0}, new int[] {2, 4, 2});
        check(7, new int[] {3, 2, 0, 1, 1}, new int[] {0, 1, 1, 4, 1});
        check(0, new int[] {4}, new int[] {4});
        check(3, new int[] {5, 1}, new int[] {2, 4});
        check(0, new int[] {2, 0, 7}, new int[] {2, 0, 7});
        check(1, new int[] {1, 0, 0, 0}, new int[] {0, 0, 0, 1});
        check(4, new int[] {0, 0, 2, 0}, new int[] {2, 0, 0, 0});
        check(2_000_000, new int[] {1_000_000, 1_000_000, 0, 0}, new int[] {0, 0, 1_000_000, 1_000_000});
        check(0, new int[] {0, 0}, new int[] {0, 0});
        check(5, new int[] {2, 0, 1, 0, 0, 0, 0}, new int[] {0, 1, 0, 0, 0, 2, 0});

        // Random inputs
        Random random = new Random(1189);
        for (int t = 0; t < 1_500; t++) {
            int[][] rows = random(random, 1 + random.nextInt(5), random.nextInt(6));
            int expected = bySteps(rows[0], rows[1]);
            if (expected != byFlows(rows[0], rows[1])) throw new IllegalStateException("the references disagree");
            check(expected, rows[0], rows[1]);
        }
        for (int t = 0; t < 400; t++) {
            int[][] rows = random(random, 1 + random.nextInt(40), random.nextInt(300));
            check(byFlows(rows[0], rows[1]), rows[0], rows[1]);
        }

        // Large inputs with known answers
        for (int n : new int[] {4_000, 200_000}) {
            int half = n / 2, unit = 1_000_000;
            int[] first = new int[n], second = new int[n], full = new int[n], even = new int[n], odd = new int[n];
            Arrays.fill(first, 0, half, unit);
            Arrays.fill(second, half, n, unit);
            Arrays.fill(full, unit);
            for (int i = 0; i < n; i++) (i % 2 == 0 ? even : odd)[i] = unit;
            check((long) half * half / 2 * unit, first, second);       // half of the food goes each way
            check((long) half * half / 2 * unit, second, first);
            check(0, full, full);
            check((long) half * unit, even, odd);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
