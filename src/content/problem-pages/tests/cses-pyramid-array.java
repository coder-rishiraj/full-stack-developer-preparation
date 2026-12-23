import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Pyramid Array page (run by `npm run problems:verify`).
 * For n up to 7, the answers for all orders come from a breadth-first search that makes real neighbour swaps,
 * starting at all pyramids. It knows nothing about the ideas of the page. Larger inputs are compared with a
 * count in blocks of positions, or with a known formula.
 * Slow programs are recognised by the name of a helper method: "tryAll" (2^(n-1) pyramids) only gets n <= 12,
 * and "peel" (n * n steps) only gets n <= 5,000. The others also get n = 200,000.
 */
class Tests {
    static int cases = 0;
    static int mostN = Integer.MAX_VALUE;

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

    static boolean isPyramid(String s) {
        int i = 1;
        while (i < s.length() && s.charAt(i - 1) < s.charAt(i)) i++;
        while (i < s.length() && s.charAt(i - 1) > s.charAt(i)) i++;
        return i == s.length();
    }

    static void orders(String done, String rest, Map<String, Integer> dist, ArrayDeque<String> queue) {
        if (rest.isEmpty() && isPyramid(done)) {
            dist.put(done, 0);
            queue.add(done);
        }
        for (int i = 0; i < rest.length(); i++) {
            orders(done + rest.charAt(i), rest.substring(0, i) + rest.substring(i + 1), dist, queue);
        }
    }

    /** The fewest swaps for every order of 1..n, written as a string of digits. */
    static Map<String, Integer> search(int n) {
        Map<String, Integer> dist = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        orders("", "1234567".substring(0, n), dist, queue);
        while (!queue.isEmpty()) {
            String s = queue.poll();
            for (int i = 0; i + 1 < n; i++) {
                String t = s.substring(0, i) + s.charAt(i + 1) + s.charAt(i) + s.substring(i + 2);
                if (!dist.containsKey(t)) {
                    dist.put(t, dist.get(s) + 1);
                    queue.add(t);
                }
            }
        }
        return dist;
    }

    /** Fewer larger values on one side than on the other, counted in blocks of 512 positions. */
    static long blocks(int[] x) {
        int n = x.length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Integer.compare(x[b], x[a]));
        boolean[] seen = new boolean[n];
        int[] block = new int[n / 512 + 1];
        long sum = 0;
        for (int k = 0; k < n; k++) {
            int p = order[k], left = 0;
            for (int b = 0; b < p / 512; b++) left += block[b];
            for (int i = p / 512 * 512; i < p; i++) if (seen[i]) left++;
            sum += Math.min(left, k - left);
            seen[p] = true;
            block[p / 512]++;
        }
        return sum;
    }

    static void check(int[] x, long want) throws Exception {
        int n = x.length;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad size: " + n);
        Set<Integer> values = new HashSet<>();
        for (int v : x) {
            if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
            if (!values.add(v)) throw new IllegalStateException("repeated value: " + v);
        }
        if (n > mostN) return;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int v : x) in.append(v).append(' ');
        String got = run(in.append('\n').toString()).trim();
        if (!got.equals("" + want)) {
            throw new AssertionError("n = " + n + ": expected " + want + " but got " + got + (n <= 20 ? " for " + Arrays.toString(x) : ""));
        }
        cases++;
    }

    static void refuse(int... x) throws Exception {
        try {
            check(x, 0);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("tryAll")) mostN = 12;
            if (m.getName().equals("peel")) mostN = 5000;
        }
        refuse();
        refuse(1, 2, 1);
        refuse(0, 1);
        refuse(1_000_000_001);

        // Examples, dry runs and edge cases of the page
        check(new int[] {2, 1, 5, 3}, 1);
        check(new int[] {3, 6, 1, 5, 2, 4}, 3);
        check(new int[] {7}, 0);
        check(new int[] {9, 4}, 0);
        check(new int[] {1, 2, 3, 4, 5}, 0);
        check(new int[] {5, 4, 3, 2, 1}, 0);
        check(new int[] {1, 3, 4, 2}, 0);
        check(new int[] {4, 2, 1, 3, 5}, 4);
        check(new int[] {1_000_000_000, 1, 999_999_999}, 1);
        check(new int[] {3, 1, 2}, 1);
        check(new int[] {1, 3, 2}, 0);

        // Every order of up to 7 values, against real swaps. The values are spread, the order is what counts.
        for (int n = 1; n <= 7; n++) {
            for (Map.Entry<String, Integer> e : search(n).entrySet()) {
                int[] x = new int[n];
                for (int i = 0; i < n; i++) x[i] = (e.getKey().charAt(i) - '0') * 142_857_142;
                if (blocks(x) != e.getValue()) throw new IllegalStateException("the reference is wrong");
                check(x, e.getValue());
            }
        }

        Random random = new Random(1747);
        for (int round = 0; round < 300; round++) {
            int[] x = different(round < 100 ? 8 + random.nextInt(5) : 8 + random.nextInt(600), random);
            check(x, blocks(x));
        }
        // The largest sizes: random, rising, falling, and small values in the middle (the largest answer)
        for (int n : new int[] {4999, 131_072, 199_999, 200_000}) {
            int[] x = different(n, random), rising = new int[n], falling = new int[n], valley = new int[n];
            int l = 0, r = n - 1;
            for (int i = 0; i < n; i++) {
                rising[i] = i + 1;
                falling[i] = 1_000_000_000 - i;
                if (i % 2 == 0) valley[l++] = n - i;
                else valley[r--] = n - i;
            }
            check(x, blocks(x));
            check(rising, 0);
            check(falling, 0);
            check(valley, (n - 1L) * (n - 1L) / 4);         // n = 200,000: 9,999,900,000
        }
        System.out.println("PASS " + cases + " cases");
    }

    static int[] different(int n, Random random) {
        Set<Integer> used = new HashSet<>();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            do x[i] = 1 + random.nextInt(1_000_000_000); while (!used.add(x[i]));
        }
        return x;
    }
}
