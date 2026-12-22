import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Restaurant Customers page (run by `npm run problems:verify`).
 * The largest inputs have n = 2 * 10^5. Counting at every arrival (method "countPresent") would need
 * 4 * 10^10 checks there, so that rung gets n up to 5,000 and the larger cases are skipped for it.
 * Small answers come from a brute force that counts the customers in every unit of time; the
 * large inputs are built so that the answer is known.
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
        int[] all = new int[2 * c.length];
        for (int i = 0; i < c.length; i++) {
            if (c[i][0] < 1 || c[i][0] >= c[i][1] || c[i][1] > 1_000_000_000) {
                throw new IllegalStateException("bad customer: " + Arrays.toString(c[i]));
            }
            all[2 * i] = c[i][0];
            all[2 * i + 1] = c[i][1];
        }
        Arrays.sort(all);
        for (int i = 1; i < all.length; i++) {
            if (all[i] == all[i - 1]) throw new IllegalStateException("the time " + all[i] + " appears twice");
        }
    }

    static int byUnits(int[][] c) {
        int last = 0, best = 0;
        for (int[] x : c) last = Math.max(last, x[1]);
        int[] count = new int[last];
        for (int[] x : c) for (int t = x[0]; t < x[1]; t++) best = Math.max(best, ++count[t]);
        return best;
    }

    static void check(int expected, int[]... c) throws Exception {
        validate(c);
        if (has("countPresent") && c.length > 5_000) return;
        StringBuilder in = new StringBuilder().append(c.length).append('\n');
        for (int[] x : c) in.append(x[0]).append(' ').append(x[1]).append('\n');
        String got = run(in.toString()).trim();
        if (!got.equals(String.valueOf(expected))) {
            String shown = in.length() > 200 ? in.substring(0, 200) + "..." : in.toString();
            throw new AssertionError("expected " + expected + " but got " + got + " for\n" + shown);
        }
        cases++;
    }

    static void refuse(int[]... c) throws Exception {
        int before = cases;
        try {
            check(0, c);
        } catch (IllegalStateException e) {
            cases = before;
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(c));
    }

    public static void main(String[] args) throws Exception {
        refuse();
        refuse(new int[] {5, 5});
        refuse(new int[] {6, 5});
        refuse(new int[] {0, 5});
        refuse(new int[] {1, 1_000_000_001});
        refuse(new int[] {1, 5}, new int[] {5, 8});      // the same time twice
        refuse(new int[200_001][]);

        // Examples, dry runs and edge cases on the page
        check(2, new int[] {5, 8}, new int[] {2, 4}, new int[] {3, 9});
        check(3, new int[] {3, 10}, new int[] {1, 4}, new int[] {6, 12}, new int[] {5, 7}, new int[] {11, 14});
        check(1, new int[] {4, 9});
        check(1, new int[] {5, 6}, new int[] {1, 2}, new int[] {3, 4});
        check(3, new int[] {1, 10}, new int[] {2, 9}, new int[] {3, 8});
        check(4, new int[] {4, 5}, new int[] {1, 6}, new int[] {2, 7}, new int[] {3, 8});
        check(2, new int[] {1, 10}, new int[] {2, 3}, new int[] {4, 5});
        check(2, new int[] {1, 1_000_000_000}, new int[] {2, 999_999_999});
        check(1, new int[] {999_999_999, 1_000_000_000});

        // Random inputs with distinct times against the count in every unit of time
        Random random = new Random(233);
        for (int t = 0; t < 3_000; t++) {
            int n = 1 + random.nextInt(9), span = 2 * n + random.nextInt(20);
            List<Integer> times = new ArrayList<>();
            for (int i = 1; i <= span; i++) times.add(i);
            Collections.shuffle(times, random);
            int[][] c = new int[n][];
            for (int i = 0; i < n; i++) {
                int a = times.get(2 * i), b = times.get(2 * i + 1);
                c[i] = new int[] {Math.min(a, b), Math.max(a, b)};
            }
            check(byUnits(c), c);
        }

        // Large inputs with known answers: everybody together, nobody together, groups of 1,000
        for (int n : new int[] {5_000, 200_000}) {
            int[][] together = new int[n][], apart = new int[n][], groups = new int[n][];
            for (int i = 0; i < n; i++) {
                together[i] = new int[] {i + 1, 1_000_000_000 - i};
                apart[i] = new int[] {1_000_000_000 - 2 * i - 1, 1_000_000_000 - 2 * i};
                int group = i / 1_000, place = i % 1_000;
                groups[i] = new int[] {group * 4_000 + place + 1, group * 4_000 + 2_000 + place};
            }
            check(n, together);
            check(1, apart);
            Collections.shuffle(Arrays.asList(groups), random);
            check(1_000, groups);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
