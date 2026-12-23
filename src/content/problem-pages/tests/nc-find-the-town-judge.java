import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Find the Town Judge page (run by `npm run problems:verify`).
 * Answers are compared with a table "who trusts whom" that is checked rule by rule. The slowest rung
 * reads all pairs once per person, at most 10^7 reads, so every rung gets the largest inputs.
 */
class Tests {
    static int cases = 0;

    /** The answer from the definition. Refuses inputs that the statement does not allow. */
    static int expected(int n, int[][] trust) {
        if (n < 1 || n > 1000 || trust.length > 10_000) throw new IllegalStateException("bad size");
        boolean[][] trusts = new boolean[n + 1][n + 1];
        for (int[] p : trust) {
            if (p.length != 2 || p[0] < 1 || p[0] > n || p[1] < 1 || p[1] > n) throw new IllegalStateException("bad label");
            if (p[0] == p[1]) throw new IllegalStateException("trusts themselves");
            if (trusts[p[0]][p[1]]) throw new IllegalStateException("pair twice");
            trusts[p[0]][p[1]] = true;
        }
        int judge = -1;
        for (int j = 1; j <= n; j++) {
            boolean ok = true;
            for (int other = 1; other <= n && ok; other++) {
                ok = !trusts[j][other] && (other == j || trusts[other][j]);
            }
            if (ok && judge != -1) throw new IllegalStateException("two judges");
            if (ok) judge = j;
        }
        return judge;
    }

    static void check(int n, int[]... trust) {
        int want = expected(n, trust);
        int[][] copy = new int[trust.length][];
        for (int i = 0; i < trust.length; i++) copy[i] = trust[i].clone();
        int got = new Solution().findJudge(n, copy);
        if (got != want) throw new AssertionError("n = " + n + ", " + trust.length + " pairs: expected " + want + " but got " + got);
        if (!Arrays.deepEquals(copy, trust)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void check(int want, int n, int[][] trust) {
        if (expected(n, trust) != want) throw new IllegalStateException("bad expected value " + want);
        check(n, trust);
    }

    static void refuse(int n, int[]... trust) {
        try {
            check(n, trust);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] p(int a, int b) {
        return new int[] {a, b};
    }

    public static void main(String[] args) {
        refuse(0);
        refuse(1001);
        refuse(3, p(1, 2), p(1, 2));
        refuse(2, p(1, 1));
        refuse(2, p(1, 3));
        refuse(2, p(0, 1));

        // Examples, dry run, edge cases and challenges on the page
        check(2, 2, new int[][] {p(1, 2)});
        check(3, 3, new int[][] {p(1, 3), p(2, 3)});
        check(-1, 3, new int[][] {p(1, 3), p(2, 3), p(3, 1)});
        check(3, 4, new int[][] {p(1, 3), p(4, 3), p(1, 4), p(2, 3)});
        check(1, 1, new int[][] {});
        check(-1, 2, new int[][] {});
        check(-1, 3, new int[][] {p(1, 2)});
        check(-1, 2, new int[][] {p(1, 2), p(2, 1)});

        // Every possible town with up to 4 people
        for (int n = 1; n <= 4; n++) {
            int pairs = n * (n - 1);
            int[][] all = new int[pairs][];
            for (int a = 1, k = 0; a <= n; a++) for (int b = 1; b <= n; b++) if (a != b) all[k++] = p(a, b);
            for (int mask = 0; mask < 1 << pairs; mask++) {
                int[][] trust = new int[Integer.bitCount(mask)][];
                for (int i = 0, k = 0; i < pairs; i++) if ((mask >> i & 1) == 1) trust[k++] = all[i];
                check(n, trust);
            }
        }

        // Random towns, half of them with a judge, some with the judge spoiled by one pair
        Random random = new Random(29);
        for (int t = 0; t < 3000; t++) {
            int n = 1 + random.nextInt(12);
            check(n, town(random, n, random.nextInt(3), random.nextInt(n * n + 1)));
        }
        // The largest inputs
        for (int kind = 0; kind < 3; kind++) check(1000, town(random, 1000, kind, 10_000));
        check(1000);
        System.out.println("PASS " + cases + " cases");
    }

    /** kind 0: anything, 1: with a judge, 2: a judge who trusts one person or misses one. */
    static int[][] town(Random random, int n, int kind, int limit) {
        boolean[][] used = new boolean[n + 1][n + 1];
        int judge = 1 + random.nextInt(n), count = 0;
        if (kind > 0) {
            for (int a = 1; a <= n; a++) if (a != judge && !used[a][judge]) { used[a][judge] = true; count++; }
            int other = 1 + random.nextInt(n);
            if (kind == 2 && other != judge) {
                if (random.nextBoolean()) { used[other][judge] = false; count--; }
                else { used[judge][other] = true; count++; }
            }
        }
        for (int tries = 0; tries < 3 * limit && count < limit; tries++) {
            int a = 1 + random.nextInt(n), b = 1 + random.nextInt(n);
            if (a == b || used[a][b] || (kind > 0 && (a == judge || b == judge))) continue;
            used[a][b] = true;
            count++;
        }
        int[][] trust = new int[count][];
        for (int a = 1, k = 0; a <= n; a++) for (int b = 1; b <= n; b++) if (used[a][b]) trust[k++] = p(a, b);
        for (int i = count - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int[] swap = trust[i];
            trust[i] = trust[j];
            trust[j] = swap;
        }
        return trust;
    }
}
