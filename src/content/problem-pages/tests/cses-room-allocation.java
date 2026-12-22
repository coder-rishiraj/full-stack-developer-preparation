import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Room Allocation page (run by `npm run problems:verify`).
 * Many plans are right, so every output is checked: the smallest number of rooms, a room from 1 to k
 * for each customer, and no two customers in one room on the same day. The smallest number comes from
 * trying every plan (tiny inputs), from counting the guests on every day (small ones), or it is known.
 * The largest inputs have n = 2 * 10^5. Scanning the rooms (method "firstFree") needs about
 * 2 * 10^10 steps there if all stays overlap, so that rung gets those inputs only up to n = 5,000.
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

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static void validate(int[][] c) {
        if (c.length < 1 || c.length > 200_000) throw new IllegalStateException("bad n: " + c.length);
        for (int[] x : c) {
            if (x[0] < 1 || x[0] > x[1] || x[1] > 1_000_000_000) {
                throw new IllegalStateException("bad customer: " + Arrays.toString(x));
            }
        }
    }

    /** Null if the output is a correct plan with k rooms, otherwise what is wrong with it. */
    static String problem(int[][] c, int k, String output) {
        StringTokenizer st = new StringTokenizer(output);
        if (st.countTokens() != c.length + 1) return "expected " + (c.length + 1) + " numbers, got " + st.countTokens();
        int rooms = Integer.parseInt(st.nextToken());
        if (rooms != k) return "expected " + k + " rooms, got " + rooms;
        long[][] stays = new long[c.length][];                 // {room, arrival, departure}
        for (int i = 0; i < c.length; i++) {
            int room = Integer.parseInt(st.nextToken());
            if (room < 1 || room > k) return "there is no room " + room;
            stays[i] = new long[] {room, c[i][0], c[i][1]};
        }
        Arrays.sort(stays, (a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        for (int i = 1; i < stays.length; i++) {
            if (stays[i][0] == stays[i - 1][0] && stays[i][1] <= stays[i - 1][2]) {
                return "room " + stays[i][0] + " is used twice on day " + stays[i][1];
            }
        }
        return null;
    }

    static int byPlans(int[][] c) {
        int k = 1;
        while (!fits(c, new int[c.length], 0, k)) k++;
        return k;
    }

    static boolean fits(int[][] c, int[] room, int i, int k) {
        if (i == c.length) return true;
        for (int r = 0; r < k; r++) {
            boolean free = true;
            for (int j = 0; j < i; j++) {
                if (room[j] == r && Math.max(c[i][0], c[j][0]) <= Math.min(c[i][1], c[j][1])) free = false;
            }
            room[i] = r;
            if (free && fits(c, room, i + 1, k)) return true;
        }
        return false;
    }

    static int byDays(int[][] c) {
        int[] guests = new int[3_001];
        int most = 0;
        for (int[] x : c) for (int d = x[0]; d <= x[1]; d++) most = Math.max(most, ++guests[d]);
        return most;
    }

    static void check(int k, int[]... c) throws Exception {
        validate(c);
        if (has("firstFree") && (long) c.length * k > 25_000_000) return;
        StringBuilder in = new StringBuilder().append(c.length).append('\n');
        for (int[] x : c) in.append(x[0]).append(' ').append(x[1]).append('\n');
        String output = run(in.toString()), wrong = problem(c, k, output);
        if (wrong != null) {
            String shown = in.length() > 200 ? in.substring(0, 200) + "..." : in.toString();
            throw new AssertionError(wrong + " for\n" + shown);
        }
        cases++;
    }

    static void refuse(int[]... c) throws Exception {
        int before = cases;
        try {
            check(1, c);
        } catch (IllegalStateException e) {
            cases = before;
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(c));
    }

    static void wrong(int[][] c, int k, String output) {
        if (problem(c, k, output) == null) throw new AssertionError("a wrong plan was accepted: " + output);
    }

    public static void main(String[] args) throws Exception {
        refuse();
        refuse(new int[] {6, 5});
        refuse(new int[] {0, 5});
        refuse(new int[] {1, 1_000_000_001});
        refuse(new int[200_001][]);

        // The checker itself
        int[][] example = {{1, 2}, {2, 4}, {4, 4}};
        if (problem(example, 2, "2\n1 2 1\n") != null || problem(example, 2, "2\n2 1 2") != null) {
            throw new AssertionError("a correct plan was refused");
        }
        wrong(example, 2, "3\n1 2 3");
        wrong(example, 2, "2\n1 2 2");       // customers 2 and 3 share day 4
        wrong(example, 2, "2\n1 1 2");       // customers 1 and 2 share day 2
        wrong(example, 2, "2\n1 3 1");
        wrong(example, 2, "2\n1 2");

        // Example, dry runs, edge cases and mistakes on the page
        check(2, example);
        check(3, new int[] {4, 6}, new int[] {1, 4}, new int[] {2, 3}, new int[] {5, 8}, new int[] {4, 5});
        check(1, new int[] {7, 7});
        check(1, new int[] {3, 4}, new int[] {1, 2}, new int[] {5, 6});
        check(2, new int[] {1, 3}, new int[] {3, 5});
        check(1, new int[] {1, 3}, new int[] {4, 5});
        check(3, new int[] {2, 2}, new int[] {2, 2}, new int[] {2, 2});
        check(2, new int[] {1, 1_000_000_000}, new int[] {1_000_000_000, 1_000_000_000});
        check(2, new int[] {1, 2}, new int[] {5, 6}, new int[] {2, 5});
        check(2, new int[] {1, 2}, new int[] {5, 6}, new int[] {2, 3}, new int[] {3, 5});
        check(2, new int[] {1, 9}, new int[] {2, 3}, new int[] {4, 5});

        // Random inputs: tiny ones against all plans, larger ones against the count per day
        Random random = new Random(236);
        for (int t = 0; t < 3_000; t++) {
            int[][] c = random(random, 1 + random.nextInt(7), 12, 6);
            int k = byPlans(c);
            if (k != byDays(c)) throw new IllegalStateException("the brute forces disagree");
            check(k, c);
        }
        for (int t = 0; t < 40; t++) {
            int[][] c = random(random, 1_000, 2_000, 1 + 12 * t);
            check(byDays(c), c);
        }

        // Large inputs with known answers: all together, one after the other, 200 groups
        for (int n : new int[] {5_000, 200_000}) {
            int[][] together = new int[n][], chain = new int[n][], groups = new int[n][];
            for (int i = 0; i < n; i++) {
                together[i] = new int[] {i + 1, 1_000_000_000 - i};
                chain[i] = new int[] {1_000_000_000 - 2 * i - 1, 1_000_000_000 - 2 * i};
                int first = i % 200 * 5_000_000 + 1;
                groups[i] = new int[] {first + random.nextInt(2_000_000), first + 2_000_000 + random.nextInt(2_000_000)};
            }
            check(n, together);
            check(1, chain);
            Collections.shuffle(Arrays.asList(groups), random);
            check(n / 200, groups);
        }
        System.out.println("PASS " + cases + " cases");
    }

    static int[][] random(Random random, int n, int days, int longest) {
        int[][] c = new int[n][];
        for (int i = 0; i < n; i++) {
            int a = 1 + random.nextInt(days);
            c[i] = new int[] {a, a + random.nextInt(longest)};
        }
        return c;
    }
}
