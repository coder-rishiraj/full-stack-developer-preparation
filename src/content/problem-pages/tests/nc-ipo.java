import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the IPO page (run by `npm run problems:verify`).
 *
 * Small inputs are checked against an independent brute force: it goes through all subsets of at most k
 * projects and tests whether a subset can be finished at all, by starting its projects in order of capital.
 *
 * Slow rungs, recognised by the name of a helper method:
 *   - tryAll (approach 1) tries every order. It skips all inputs with more than 8 projects.
 *   - bestAffordable (approach 2) scans all projects in every round. Its largest cases use n = 10^5 with
 *     k = 1000, and n = k = 10^4, instead of n = k = 10^5.
 * That way every block finishes in a few seconds.
 */
class Tests {
    static final int MAX_N = 100_000;
    static int cases = 0;
    static boolean exhaustive = false;
    static boolean scanning = false;

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            exhaustive |= m.getName().equals("tryAll");
            scanning |= m.getName().equals("bestAffordable");
        }

        // Section 1: official examples
        check(2, 0, new int[] {1, 2, 3}, new int[] {0, 1, 1}, 4);
        check(3, 0, new int[] {1, 2, 3}, new int[] {0, 1, 2}, 6);
        // Section 4: every dry run
        check(3, 0, new int[] {2, 5, 1, 3}, new int[] {1, 4, 0, 1}, 9);

        // Edge cases from sections 3 and 7
        check(5, 2, new int[] {9, 9}, new int[] {3, 4}, 2);                         // nothing affordable
        check(10, 1, new int[] {1, 2}, new int[] {1, 1}, 4);                        // k larger than n
        check(1, 0, new int[] {4, 7, 7}, new int[] {0, 1, 1}, 4);                   // one pick, 7 is locked at first
        check(2, 0, new int[] {0, 5}, new int[] {0, 1}, 0);                         // profit 0 unlocks nothing
        check(3, 0, new int[] {1, 1, 9}, new int[] {0, 0, 3}, 2);                   // stuck in the middle
        check(2, 5, new int[] {4, 6, 5}, new int[] {5, 0, 3}, 16);                  // everything open from the start
        check(2, 3, new int[] {7}, new int[] {3}, 10);                              // capital equal to w
        check(2, 1, new int[] {3, 3, 3}, new int[] {1, 1, 1}, 7);                   // ties
        check(1, 1_000_000_000, new int[] {10_000}, new int[] {1_000_000_000}, 1_000_010_000);
        // Inputs used in sections 9 and 11
        check(1, 0, new int[] {1, 2}, new int[] {0, 0}, 2);
        check(2, 1, new int[] {1, 5}, new int[] {0, 1}, 7);

        // The guard
        mustReject("k = 0", () -> check(0, 0, new int[] {1}, new int[] {0}, 0));
        mustReject("no projects", () -> check(1, 0, new int[] {}, new int[] {}, 0));
        mustReject("different lengths", () -> check(1, 0, new int[] {1}, new int[] {0, 0}, 1));
        mustReject("negative profit", () -> check(1, 0, new int[] {-1}, new int[] {0}, 0));
        mustReject("profit above 10^4", () -> check(1, 0, new int[] {10_001}, new int[] {0}, 10_001));
        mustReject("capital above 10^9", () -> check(1, 0, new int[] {1}, new int[] {1_000_000_001}, 0));
        mustReject("w above 10^9", () -> check(1, 1_000_000_001, new int[] {1}, new int[] {0}, 0));

        // Random small inputs against the brute force
        Random random = new Random(20261222L);
        for (int t = 0; t < 6_000; t++) {
            int n = 1 + random.nextInt(t % 3 == 0 ? 8 : 6);
            int[] profits = new int[n];
            int[] capital = new int[n];
            int range = 1 + random.nextInt(12);
            for (int i = 0; i < n; i++) {
                profits[i] = random.nextInt(1 + random.nextInt(6));
                capital[i] = random.nextInt(range);
            }
            int k = 1 + random.nextInt(n + 1);
            int w = random.nextInt(4);
            check(k, w, profits, capital, bruteForce(k, w, profits, capital));
        }

        if (!exhaustive) {
            large(random);
        }
        System.out.println("PASS " + cases + " cases");
    }

    static void large(Random random) {
        int n = MAX_N;
        int k = scanning ? 1_000 : MAX_N;
        // The largest possible answer: w = 10^9 and every pick earns 10^4
        int[] top = new int[n];
        Arrays.fill(top, 10_000);
        int[] dear = new int[n];
        Arrays.fill(dear, 1_000_000_000);
        check(k, 1_000_000_000, top, dear, 1_000_000_000 + 10_000 * k);

        // A chain: each project unlocks exactly the next one, given in shuffled order
        int m = scanning ? 10_000 : MAX_N;
        int[] one = new int[m];
        Arrays.fill(one, 1);
        int[] chain = new int[m];
        for (int i = 0; i < m; i++) {
            chain[i] = i;
        }
        for (int i = m - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = chain[i];
            chain[i] = chain[j];
            chain[j] = tmp;
        }
        check(m, 0, one, chain, m);

        // Everything open: the answer is w plus the k largest profits
        int[] profits = new int[n];
        for (int i = 0; i < n; i++) {
            profits[i] = random.nextInt(10_001);
        }
        int[] sorted = profits.clone();
        Arrays.sort(sorted);
        int expected = 7;
        for (int i = 0; i < k / 2; i++) {
            expected += sorted[n - 1 - i];
        }
        check(k / 2, 7, profits, new int[n], expected);

        // Nothing affordable at the largest size
        check(MAX_N, 999_999_999, top, dear, 999_999_999);
    }

    /** All subsets of at most k projects; a subset works if its projects can be started in order of capital. */
    static int bruteForce(int k, int w, int[] profits, int[] capital) {
        int n = profits.length;
        int best = w;
        for (int subset = 0; subset < 1 << n; subset++) {
            if (Integer.bitCount(subset) > k) {
                continue;
            }
            int money = w;
            boolean possible = true;
            for (int c = 0; c < 12; c++) {              // capital values below 12 only
                for (int i = 0; i < n; i++) {
                    if ((subset >> i & 1) == 1 && capital[i] == c) {
                        possible &= c <= money;
                        money += profits[i];
                    }
                }
            }
            if (possible) {
                best = Math.max(best, money);
            }
        }
        return best;
    }

    static void guard(int k, int w, int[] profits, int[] capital) {
        if (k < 1 || k > MAX_N || w < 0 || w > 1_000_000_000) {
            throw new IllegalStateException("bad test case: k or w");
        }
        if (profits.length < 1 || profits.length > MAX_N || profits.length != capital.length) {
            throw new IllegalStateException("bad test case: length");
        }
        for (int i = 0; i < profits.length; i++) {
            if (profits[i] < 0 || profits[i] > 10_000 || capital[i] < 0 || capital[i] > 1_000_000_000) {
                throw new IllegalStateException("bad test case: value at " + i);
            }
        }
    }

    static void check(int k, int w, int[] profits, int[] capital, int expected) {
        guard(k, w, profits, capital);
        int got = new Solution().findMaximizedCapital(k, w, profits.clone(), capital.clone());
        if (got != expected) {
            String input = profits.length > 20 ? profits.length + " projects"
                    : "profits " + Arrays.toString(profits) + ", capital " + Arrays.toString(capital);
            throw new AssertionError("k " + k + ", w " + w + ", " + input + ": expected " + expected + " but got " + got);
        }
        cases++;
    }

    static void mustReject(String label, Runnable badCase) {
        try {
            badCase.run();
        } catch (IllegalStateException expected) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid case: " + label);
    }
}
