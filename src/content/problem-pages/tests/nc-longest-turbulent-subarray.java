import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Longest Turbulent Subarray page (run by `npm run problems:verify`).
 * The expected answer tests every subarray against the formal definition with even and odd positions, and
 * comes from formulas for the large arrays. Slow rung: extending from every start (method
 * "extendFromEachStart") needs n * n / 2 steps when the whole array is turbulent, so it gets at most 10,000 values.
 */
class Tests {
    static int cases = 0;
    static int largest = 40_000;

    static void validate(int[] arr) {
        if (arr.length < 1 || arr.length > 40_000) throw new IllegalStateException("bad length: " + arr.length);
        for (int v : arr) if (v < 0 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
    }

    /** The definition: larger than the next one at every position of one parity, smaller at all others. */
    static boolean turbulent(int[] arr, int i, int j) {
        boolean first = true, second = true;
        for (int k = i; k < j; k++) {
            boolean odd = k % 2 == 1;
            first &= odd ? arr[k] > arr[k + 1] : arr[k] < arr[k + 1];
            second &= odd ? arr[k] < arr[k + 1] : arr[k] > arr[k + 1];
        }
        return first || second;
    }

    static int brute(int[] arr) {
        int best = 0;
        for (int i = 0; i < arr.length; i++) {
            for (int j = i; j < arr.length; j++) if (turbulent(arr, i, j)) best = Math.max(best, j - i + 1);
        }
        return best;
    }

    static void small(int... arr) {
        validate(arr);
        check(arr, brute(arr));
    }

    static void example(int want, int... arr) {
        validate(arr);
        if (brute(arr) != want) throw new IllegalStateException("wrong expected value for " + Arrays.toString(arr));
        check(arr, want);
    }

    static void check(int[] arr, int want) {
        validate(arr);
        if (arr.length > largest) return;
        String shown = arr.length <= 20 ? Arrays.toString(arr) : arr.length + " values";
        int[] input = arr.clone();
        int got = new Solution().maxTurbulenceSize(input);
        if (got != want) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        if (!Arrays.equals(input, arr)) throw new AssertionError(shown + ": the input was changed");
        cases++;
    }

    static void refuse(int... arr) {
        try {
            small(arr);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("extendFromEachStart")) largest = 10_000;
        }
        refuse();
        refuse(-1);
        refuse(3, 1_000_000_001);

        // Examples, dry runs and edge cases on the page
        example(5, 9, 4, 2, 10, 7, 8, 8, 1, 9);
        example(2, 4, 8, 12, 16);
        example(1, 100);
        example(4, 3, 5, 5, 2, 4, 1, 0);
        example(1, 7, 7, 7);
        example(1, 7, 7);
        example(2, 7, 3);
        example(4, 1, 5, 2, 6);
        example(3, 6, 6, 1, 6);
        example(3, 0, 1_000_000_000, 0);
        example(3, 5, 3, 4, 5, 4);
        example(2, 9, 8, 7);

        // Every array of up to 7 values between 0 and 3
        for (int n = 1; n <= 7; n++) {
            for (int code = 0; code < 1 << 2 * n; code++) {
                int[] arr = new int[n];
                for (int i = 0; i < n; i++) arr[i] = code >> 2 * i & 3;
                small(arr);
            }
        }
        Random random = new Random(978);
        for (int t = 0; t < 1500; t++) {
            int[] arr = new int[1 + random.nextInt(40)];
            int limit = random.nextBoolean() ? 1 + random.nextInt(8) : 1_000_000_001;
            for (int i = 0; i < arr.length; i++) arr[i] = random.nextInt(limit);
            // Often make most steps flip, so that long turbulent pieces appear
            if (t % 3 == 0) for (int i = 0; i < arr.length; i += 2) arr[i] /= 4;
            small(arr);
        }

        for (int n : new int[] {1_000, 10_000, 40_000}) {
            int[] flip = new int[n], rise = new int[n], same = new int[n], broken = new int[n];
            for (int i = 0; i < n; i++) {
                flip[i] = i % 2 == 0 ? 0 : 1_000_000_000;
                rise[i] = i;
                same[i] = 1_000_000_000;
                broken[i] = flip[i];
            }
            broken[n / 2 + 1] = broken[n / 2];              // one pair of equal neighbours in the middle
            check(flip, n);
            check(rise, 2);
            check(same, 1);
            check(broken, n / 2 + 1);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
