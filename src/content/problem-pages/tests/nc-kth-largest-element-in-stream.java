import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class KthLargest" on the Kth Largest Element in a Stream page (run by
 * `npm run problems:verify`). The reference counts, for each score, how many scores are larger.
 * The rung that sorts on every add (field "scores") gets the full size (10^4 scores and 10^4 adds)
 * once; every other rung gets it with several kinds of data.
 */
class Tests {
    static final int LIMIT = 10_000;
    static int cases = 0;

    static void requireValid(int k, int[] nums, int[] adds) {
        if (nums.length > LIMIT || adds.length > LIMIT) throw new IllegalStateException("bad test case: too many scores");
        if (k < 1 || k > nums.length + 1) throw new IllegalStateException("bad test case: k = " + k + ", n = " + nums.length);
        for (int[] part : new int[][] {nums, adds}) {
            for (int v : part) if (Math.abs(v) > LIMIT) throw new IllegalStateException("bad test case: score " + v);
        }
    }

    /** The value v with fewer than k scores above it and at least k scores at or above it. */
    static int[] slowAnswers(int k, int[] nums, int[] adds) {
        List<Integer> all = new ArrayList<>();
        for (int v : nums) all.add(v);
        int[] want = new int[adds.length];
        for (int i = 0; i < adds.length; i++) {
            all.add(adds[i]);
            boolean found = false;
            for (int v : all) {
                int above = 0, same = 0;
                for (int w : all) {
                    if (w > v) above++;
                    if (w == v) same++;
                }
                if (above < k && above + same >= k) {
                    want[i] = v;
                    found = true;
                }
            }
            if (!found) throw new IllegalStateException("no k-th largest");
        }
        return want;
    }

    /** For large inputs: a histogram, read from the top down. */
    static int[] histogramAnswers(int k, int[] nums, int[] adds) {
        int[] count = new int[2 * LIMIT + 1];
        for (int v : nums) count[v + LIMIT]++;
        int[] want = new int[adds.length];
        for (int i = 0; i < adds.length; i++) {
            count[adds[i] + LIMIT]++;
            int seen = 0, v = 2 * LIMIT;
            while ((seen += count[v]) < k) v--;
            want[i] = v - LIMIT;
        }
        return want;
    }

    static void run(int k, int[] nums, int[] adds, int[] want) {
        requireValid(k, nums, adds);
        int[] given = nums.clone();
        KthLargest object = new KthLargest(k, given);
        for (int i = 0; i < adds.length; i++) {
            int got = object.add(adds[i]);
            if (got != want[i]) {
                String where = nums.length + adds.length > 60 ? "large case" : Arrays.toString(nums) + " then " + Arrays.toString(adds);
                throw new AssertionError("k = " + k + ", " + where + ": call " + (i + 1) + " expected " + want[i] + " but got " + got);
            }
        }
        if (!Arrays.equals(given, nums)) throw new AssertionError("nums was changed");
        cases++;
    }

    static void check(int k, int[] nums, int[] adds) {
        requireValid(k, nums, adds);
        run(k, nums, adds, slowAnswers(k, nums, adds));
    }

    static void expect(int k, int[] nums, int[] adds, int... want) {
        if (!Arrays.equals(slowAnswers(k, nums, adds), want)) throw new IllegalStateException("bad expected values for k = " + k);
        check(k, nums, adds);
    }

    static void large(int k, int[] nums, int[] adds) {
        run(k, nums, adds, histogramAnswers(k, nums, adds));
    }

    static void refuse(int k, int[] nums, int... adds) {
        try {
            check(k, nums, adds);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: k = " + k);
    }

    static int[] a(int... values) {
        return values;
    }

    public static void main(String[] args) {
        refuse(0, a(1), 1);
        refuse(3, a(1), 1);
        refuse(1, a(10_001), 1);
        refuse(1, a(), -10_001);

        // Examples, dry runs and edge cases on the page
        expect(3, a(4, 5, 8, 2), a(3, 5, 10, 9, 4), 4, 5, 5, 8, 8);
        expect(4, a(7, 7, 7, 7, 8, 3), a(2, 10, 9, 9), 7, 7, 7, 8);
        expect(1, a(), a(-3, -2, -4, 0, 4), -3, -2, -2, 0, 4);
        expect(2, a(0), a(-1, 1, -2, -4, 3), -1, 0, 0, 0, 1);
        expect(3, a(5, 5), a(5, 6, 5), 5, 5, 5);
        expect(2, a(-10_000, 10_000), a(10_000, -10_000, 10_000), 10_000, 10_000, 10_000);
        expect(1, a(), a(-10_000), -10_000);
        expect(2, a(-10_000), a(-10_000, -9_999), -10_000, -10_000);

        Random random = new Random(207);
        for (int t = 0; t < 4000; t++) {
            int n = random.nextInt(9), range = new int[] {2, 6, LIMIT}[t % 3];
            int[] nums = random.ints(n, -range, range + 1).toArray();
            check(1 + random.nextInt(n + 1), nums, random.ints(1 + random.nextInt(10), -range, range + 1).toArray());
        }

        // Full size: 10^4 scores and 10^4 adds
        boolean slow = false;
        for (Field f : KthLargest.class.getDeclaredFields()) if (f.getName().equals("scores")) slow = true;
        int[] nums = random.ints(LIMIT, -LIMIT, LIMIT + 1).toArray();
        int[] adds = random.ints(LIMIT, -LIMIT, LIMIT + 1).toArray();
        large(5000, nums, adds);
        if (!slow) {
            int[] rising = new int[LIMIT], falling = new int[LIMIT], equal = new int[LIMIT];
            for (int i = 0; i < LIMIT; i++) {
                rising[i] = i + 1;
                falling[i] = -i;
            }
            for (int k : new int[] {1, 10, LIMIT, LIMIT + 1}) {
                large(k, nums, adds);
                large(k, falling, rising);
                large(k, rising, falling);
                large(k, equal, equal);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
