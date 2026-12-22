import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Hand of Straights page (run by `npm run problems:verify`).
 * Small hands are compared with a brute force that tries every number of groups starting at every
 * value. Large answers are known from how the hand was built. The first rung (method "deal") can
 * need about k^(n/k) attempts, so it only gets hands of up to 14 cards. The quadratic rung gets
 * everything, at most about 1.5 * 10^8 steps for one hand. The hand must be unchanged.
 */
class Tests {
    static int cases = 0;
    static int maxSize = 10_000;

    static void validate(int[] hand, int k) {
        if (hand.length < 1 || hand.length > 10_000) throw new IllegalStateException("bad n: " + hand.length);
        if (k < 1 || k > hand.length) throw new IllegalStateException("bad groupSize: " + k);
        for (int x : hand) if (x < 0 || x > 1_000_000_000) throw new IllegalStateException("bad card: " + x);
    }

    /** Values must be small. Tries every number of groups that start at value v, then goes on. */
    static boolean brute(int[] count, int v, int k) {
        if (v == count.length) {
            for (int c : count) if (c != 0) return false;
            return true;
        }
        if (brute(count, v + 1, k)) return true;
        if (v + k > count.length) return false;
        for (int j = 0; j < k; j++) if (count[v + j] == 0) return false;
        for (int j = 0; j < k; j++) count[v + j]--;
        boolean ok = brute(count, v, k);
        for (int j = 0; j < k; j++) count[v + j]++;
        return ok;
    }

    static boolean brute(int[] hand, int k) {
        int low = Arrays.stream(hand).min().getAsInt(), high = Arrays.stream(hand).max().getAsInt();
        int[] count = new int[high - low + 1];
        for (int x : hand) count[x - low]++;
        return brute(count, 0, k);
    }

    static void check(boolean want, int k, int... hand) {
        validate(hand, k);
        if (hand.length <= 12 && Arrays.stream(hand).max().getAsInt() - Arrays.stream(hand).min().getAsInt() <= 20
                && brute(hand, k) != want) {
            throw new IllegalStateException("bad expected value for " + Arrays.toString(hand) + ", " + k);
        }
        if (hand.length > maxSize) return;
        int[] copy = hand.clone();
        boolean got = new Solution().isNStraightHand(copy, k);
        String shown = Arrays.toString(hand);
        if (shown.length() > 200) shown = shown.substring(0, 200) + "...";
        if (got != want) throw new AssertionError(shown + ", " + k + ": expected " + want + " but got " + got);
        if (!Arrays.equals(copy, hand)) throw new AssertionError("the hand was changed: " + shown);
        cases++;
    }

    static void refuse(int k, int... hand) {
        try {
            check(true, k, hand);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(hand) + ", " + k);
    }

    static void shuffle(int[] a, Random random) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1), t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("deal")) maxSize = 14;
        refuse(1);
        refuse(0, 1, 2);
        refuse(3, 1, 2);
        refuse(1, -1);
        refuse(1, 1_000_000_001);
        refuse(3, 1, 2, 4);                              // a wrong expected value

        // Examples, dry runs, edge cases and mistakes on the page
        check(true, 3, 1, 2, 3, 6, 2, 3, 4, 7, 8);
        check(false, 4, 1, 2, 3, 4, 5);
        check(true, 3, 4, 3, 1, 5, 2, 3);
        check(false, 3, 1, 1, 2, 3, 3, 4);
        check(true, 1, 5);
        check(true, 1, 7, 0, 7);
        check(true, 4, 4, 2, 1, 3);
        check(false, 4, 4, 2, 1, 5);
        check(true, 2, 1, 1, 2, 2);
        check(false, 2, 8, 8);
        check(true, 2, 1_000_000_000, 0, 1, 999_999_999);
        check(false, 2, 1_000_000_000, 1_000_000_000);
        check(false, 3, 1, 2, 3, 4, 6, 7);
        check(true, 3, 2, 1, 3);
        check(true, 3, 1, 2, 2, 3, 3, 4);
        check(true, 3, 1, 1, 1, 2, 2, 2, 3, 3, 3);

        // The largest hands: built from groups (true), and with one card moved by 1 (false)
        Random random = new Random(26);
        for (int n : new int[] {12, 10_000}) {
            for (int k : new int[] {1, 2, 4, n / 4, n / 2, n}) {
                for (int range : new int[] {1, 3, n, 1_000_000_001}) {
                    int[] hand = new int[n];
                    for (int g = 0; g < n / k; g++) {
                        int start = random.nextInt(Math.min(range, 1_000_000_002 - k));
                        for (int j = 0; j < k; j++) hand[g * k + j] = start + j;
                    }
                    shuffle(hand, random);
                    check(true, k, hand);
                    if (k > 1) {                         // the sum no longer fits any set of groups
                        int at = random.nextInt(n);
                        hand[at] += hand[at] == 1_000_000_000 ? -1 : 1;
                        check(false, k, hand);
                    }
                }
            }
            int[] same = new int[n];
            Arrays.fill(same, 1_000_000_000);
            check(true, 1, same);
            check(false, 2, same);
            int[] down = new int[n];
            for (int i = 0; i < n; i++) down[i] = n - i;
            check(true, n, down);
            check(true, 2, down);
        }
        int[] prime = new int[9_973];
        for (int i = 0; i < prime.length; i++) prime[i] = i;
        check(false, 2, prime);

        // Every hand of up to 6 cards with values 0..4, and random ones
        for (int n = 1; n <= 6; n++) {
            int all = (int) Math.pow(5, n);
            for (int code = 0; code < all; code++) {
                int[] hand = new int[n];
                for (int i = 0, x = code; i < n; i++, x /= 5) hand[i] = x % 5;
                for (int k = 1; k <= n; k++) check(brute(hand, k), k, hand);
            }
        }
        for (int t = 0; t < 4_000; t++) {
            int k = 2 + random.nextInt(3), n = k * (1 + random.nextInt(12 / k));
            int[] hand = new int[n];
            for (int i = 0; i < n; i++) hand[i] = i % k == 0 ? random.nextInt(6) : hand[i - 1] + 1;
            if (random.nextInt(3) == 0) hand[random.nextInt(n)] = random.nextInt(8);
            shuffle(hand, random);
            check(brute(hand, k), k, hand);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
