import java.lang.reflect.Method;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Jump Game VII page (run by `npm run problems:verify`).
 * The reference is a breadth-first closure: it repeats "mark every place one jump away from a marked place"
 * until nothing changes. For long strings a second reference with prefix sums is used, which is
 * compared with the first one on all short cases.
 * Slow rungs: the plain recursion (method "reachesEnd") only gets strings with up to 22 characters. The
 * look-back table (method "anyReachable") only gets up to 3,000, since it can need n * n / 4 checks.
 */
class Tests {
    static int cases = 0;
    static int limit = 100_000;

    static boolean closure(String s, int min, int max) {
        int n = s.length();
        boolean[] marked = new boolean[n];
        marked[0] = true;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int i = n - 1; i >= 0; i--) {
                if (!marked[i]) continue;
                for (int jump = min; jump <= max; jump++) {
                    int j = i + jump;
                    if (j < n && s.charAt(j) == '0' && !marked[j]) {
                        marked[j] = true;
                        changed = true;
                    }
                }
            }
        }
        return marked[n - 1];
    }

    static boolean byPrefixSums(String s, int min, int max) {
        int n = s.length();
        int[] before = new int[n + 1];                      // before[k] = reachable places among the first k
        before[1] = 1;
        for (int j = 1; j < n; j++) {
            int from = Math.max(0, j - max), to = Math.max(0, j - min + 1);
            boolean ok = s.charAt(j) == '0' && before[to] > before[from];
            before[j + 1] = before[j] + (ok ? 1 : 0);
        }
        return before[n] > before[n - 1];
    }

    static void check(String s, int min, int max) {
        int n = s.length();
        if (n < 2 || n > 100_000) throw new IllegalStateException("bad length " + n);
        if (s.charAt(0) != '0' || !s.matches("[01]*+")) throw new IllegalStateException("bad string");
        if (min < 1 || min > max || max >= n) throw new IllegalStateException("bad jumps " + min + ", " + max);
        if (n > limit) return;
        boolean want = byPrefixSums(s, min, max);
        if (n <= 60 && closure(s, min, max) != want) throw new IllegalStateException("the two references differ");
        boolean got = new Solution().canReach(s, min, max);
        if (got != want) {
            String shown = n <= 60 ? s : "length " + n;
            throw new AssertionError(shown + ", " + min + ", " + max + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(boolean expected, String s, int min, int max) {
        if (byPrefixSums(s, min, max) != expected) throw new IllegalStateException("bad expected value");
        check(s, min, max);
    }

    static void refuse(String s, int min, int max) {
        try {
            check(s, min, max);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static String random(Random random, int n, double ones) {
        StringBuilder sb = new StringBuilder("0");
        while (sb.length() < n) sb.append(random.nextDouble() < ones ? '1' : '0');
        if (random.nextInt(4) > 0) sb.setCharAt(n - 1, '0');
        return sb.toString();
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("reachesEnd")) limit = 22;
            if (m.getName().equals("anyReachable")) limit = 3_000;
        }
        refuse("0", 1, 1);
        refuse("10", 1, 1);
        refuse("0a0", 1, 1);
        refuse("000", 0, 1);
        refuse("000", 2, 1);
        refuse("000", 1, 3);

        // Examples, dry runs, edge cases and traces on the page
        expect(true, "011010", 2, 3);
        expect(false, "01101110", 2, 3);
        expect(true, "0100100", 2, 3);
        expect(true, "00", 1, 1);
        expect(false, "01", 1, 1);
        expect(false, "0000", 2, 2);
        expect(true, "00000", 2, 2);
        expect(true, "01110", 1, 4);
        expect(false, "01110", 1, 3);
        expect(false, "0".repeat(19) + "1", 1, 2);

        Random random = new Random(1871);
        for (int t = 0; t < 6_000; t++) {
            int n = 2 + random.nextInt(t % 2 == 0 ? 12 : 21);
            int min = 1 + random.nextInt(Math.min(4, n - 1));
            int max = min + random.nextInt(Math.min(4, n - min));
            check(random(random, n, 0.2 + 0.2 * (t % 4)), min, max);
        }
        for (int t = 0; t < 300; t++) {
            int n = 100 + random.nextInt(2_900);
            int min = 1 + random.nextInt(t % 2 == 0 ? 10 : n - 1);
            int max = min + random.nextInt(Math.min(t % 3 == 0 ? 5 : 200, n - min));
            check(random(random, n, 0.1 + 0.2 * (t % 5)), min, max);
        }
        // The largest strings: a wall that makes looking back slow, only zeros, steps of one
        for (int n : new int[]{3_000, 100_000}) {
            int half = n / 2;
            expect(false, "0" + "1".repeat(half) + "0".repeat(n - 1 - half), 1, half);
            expect(true, "0" + "1".repeat(half - 1) + "0".repeat(n - half), 1, half);
            expect(true, "0".repeat(n), 1, half);
            expect(true, "0".repeat(n), 1, 1);
            expect(true, "0".repeat(n), n - 1, n - 1);
            expect(false, "0".repeat(n), n - 2, n - 2);
            expect(true, "0".repeat(n), half, n - 1);
            expect(false, "0".repeat(n - 1) + "1", 1, n - 1);
            expect(false, "0".repeat(n), 2, 2);
        }
        for (int t = 0; t < 20; t++) {
            int min = 1 + random.nextInt(40_000);
            check(random(random, 100_000, 0.5), min, min + random.nextInt(50_000));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
