import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Last Stone Weight II page (run by `npm run problems:verify`).
 * Up to 6 stones the expected weight is found by playing every game. Up to 14 stones it comes from all
 * 2^n splits into two groups, above that from the set of all reachable differences. Where two references
 * apply, they must agree. This also tests the claim that the best split can be played.
 * Slow rungs: the solution that plays every game (method "play") only gets up to 6 stones, the one that
 * tries every sign (method "trySigns") up to 18.
 */
class Tests {
    static final Map<String, Integer> PLAYED = new HashMap<>();
    static int cases = 0;
    static int limit = 30;

    /** Plays every game on a sorted array. Equal situations are solved once. */
    static int everyGame(int[] stones) {
        if (stones.length == 0) return 0;
        if (stones.length == 1) return stones[0];
        String key = Arrays.toString(stones);
        Integer known = PLAYED.get(key);
        if (known != null) return known;
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < stones.length; i++) {
            for (int j = 0; j < i; j++) {
                int left = stones[i] - stones[j], size = 0;
                int[] next = new int[stones.length - (left == 0 ? 2 : 1)];
                for (int k = 0; k < stones.length; k++) if (k != i && k != j) next[size++] = stones[k];
                if (left > 0) next[size] = left;
                Arrays.sort(next);
                best = Math.min(best, everyGame(next));
            }
        }
        PLAYED.put(key, best);
        return best;
    }

    static int everySplit(int[] stones) {
        int best = Integer.MAX_VALUE;
        for (int mask = 0; mask < 1 << stones.length; mask++) {
            int difference = 0;
            for (int i = 0; i < stones.length; i++) difference += (mask >> i & 1) == 1 ? stones[i] : -stones[i];
            best = Math.min(best, Math.abs(difference));
        }
        return best;
    }

    static int differences(int[] stones) {
        Set<Integer> reached = new HashSet<>();
        reached.add(0);
        for (int s : stones) {
            Set<Integer> next = new HashSet<>();
            for (int d : reached) {
                next.add(d + s);
                next.add(Math.abs(d - s));
            }
            reached = next;
        }
        int best = Integer.MAX_VALUE;
        for (int d : reached) best = Math.min(best, d);
        return best;
    }

    static int wanted(int[] stones) {
        int want = differences(stones);
        if (stones.length <= 14 && everySplit(stones) != want) throw new IllegalStateException("bad reference");
        if (stones.length <= 6) {
            int[] sorted = stones.clone();
            Arrays.sort(sorted);
            if (everyGame(sorted) != want) throw new IllegalStateException("games and splits differ");
        }
        return want;
    }

    static void check(int... stones) {
        boolean ok = stones.length >= 1 && stones.length <= 30;
        for (int s : stones) ok &= s >= 1 && s <= 100;
        if (!ok) throw new IllegalStateException("invalid case");
        if (stones.length > limit) return;
        int want = wanted(stones);
        int[] copy = stones.clone();
        int got = new Solution().lastStoneWeightII(copy);
        if (got != want) {
            throw new AssertionError(Arrays.toString(stones) + ": expected " + want + " but got " + got);
        }
        if (!Arrays.equals(copy, stones)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void expect(int want, int... stones) {
        if (wanted(stones) != want) throw new IllegalStateException("bad expected value " + want);
        check(stones);
    }

    static void refuse(int... stones) {
        try {
            check(stones);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] random(Random random, int n, int max) {
        int[] stones = new int[n];
        for (int i = 0; i < n; i++) stones[i] = 1 + random.nextInt(max);
        return stones;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("play")) limit = 6;
            if (m.getName().equals("trySigns")) limit = 18;
        }
        refuse();
        refuse(0);
        refuse(5, 101);
        refuse(new int[31]);

        expect(1, 2, 7, 4, 1, 8, 1);                        // the two LeetCode examples
        expect(5, 31, 26, 33, 21, 40);
        expect(1, 7, 3, 4, 5);                              // all dry runs
        expect(5, 5);
        expect(1, 1);
        expect(100, 100);
        expect(0, 3, 3);
        expect(99, 1, 100);
        expect(8, 10, 1, 1);
        expect(2, 2, 2, 2);
        expect(0, 2, 2, 2, 3, 3);
        expect(0, 4, 5, 6, 7, 8);

        Random random = new Random(38);
        for (int t = 0; t < 400; t++) check(random(random, 1 + random.nextInt(6), 1 + random.nextInt(25)));
        for (int t = 0; t < 60; t++) check(random(random, 2 + random.nextInt(5), 100));
        for (int t = 0; t < 60; t++) check(random(random, 7 + random.nextInt(8), 100));
        for (int t = 0; t < 10; t++) check(random(random, 15 + random.nextInt(4), 100));
        for (int t = 0; t < 60; t++) check(random(random, 19 + random.nextInt(12), 100));
        int[] heavy = new int[30], light = new int[30];
        Arrays.fill(heavy, 100);
        Arrays.fill(light, 1);
        check(heavy);
        check(light);
        heavy[29] = 99;
        check(heavy);
        light[7] = 100;                                     // one stone against 29 light ones
        check(light);
        System.out.println("PASS " + cases + " cases");
    }
}
