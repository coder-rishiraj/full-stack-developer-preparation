import java.lang.reflect.Method;
import java.util.Random;

/**
 * Tests for every "class MedianFinder" on the Find Median From Data Stream page (run by `npm run problems:verify`).
 *
 * The reference counts how often each value occurred and walks along the counters to the middle. It sorts
 * nothing and compares nothing. In the largest cases it is asked only now and then.
 *
 * Slow rung: approach 1 sorts all numbers for each query. It is recognised by its helper method sortedCopy,
 * and its largest cases use 1,000 calls instead of 50,000, so that every block finishes in a few seconds.
 */
class Tests {
    static final int MAX_VALUE = 100_000;
    static final int MAX_CALLS = 50_000;
    static int cases = 0;

    /** One object under test, driven in lockstep with the reference. */
    static final class Run {
        final String label;
        final MedianFinder finder = new MedianFinder();
        final int[] times = new int[2 * MAX_VALUE + 1];
        int min = MAX_VALUE;
        int size = 0;
        int calls = 0;

        Run(String label) {
            this.label = label;
        }

        void countCall() {
            if (++calls > MAX_CALLS) {
                throw new IllegalStateException(label + ": bad test case, more than 5*10^4 calls");
            }
        }

        Run add(int... numbers) {
            for (int num : numbers) {
                countCall();
                if (num < -MAX_VALUE || num > MAX_VALUE) {
                    throw new IllegalStateException(label + ": bad test case, value " + num);
                }
                times[num + MAX_VALUE]++;
                min = Math.min(min, num);
                size++;
                finder.addNum(num);
            }
            return this;
        }

        double reference() {
            int sum = 0;
            for (int rank : new int[] {(size - 1) / 2, size / 2}) {      // the same rank twice if size is odd
                int v = min;
                int before = times[v + MAX_VALUE];
                while (before <= rank) {
                    v++;
                    before += times[v + MAX_VALUE];
                }
                sum += v;
            }
            return sum * 0.5;
        }

        Run median() {
            countCall();
            if (size == 0) {
                throw new IllegalStateException(label + ": bad test case, no number yet");
            }
            double expected = reference();
            double got = finder.findMedian();
            if (Math.abs(got - expected) > 1e-5) {
                throw new AssertionError(label + ": call " + calls + ", expected " + expected + " but got " + got);
            }
            return this;
        }

        Run median(double byHand) {
            if (size > 0 && reference() != byHand) {
                throw new IllegalStateException(label + ": bad test case, the median is " + reference());
            }
            return median();
        }

        void done() {
            cases++;
        }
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

    public static void main(String[] args) {
        boolean slow = false;
        for (Method m : MedianFinder.class.getDeclaredMethods()) {
            slow |= m.getName().equals("sortedCopy");
        }
        int calls = slow ? 1_000 : MAX_CALLS;

        // Section 1: the official example
        new Run("official example").add(1, 2).median(1.5).add(3).median(2.0).done();
        // Section 4: every dry run
        new Run("dry run").add(5).median(5).add(2).median(3.5).add(8).median(5).add(9).median(6.5).add(3).median(5).done();
        new Run("dry run of the alternative").add(40).median(40).add(-7).median(16.5).add(100).median(40)
                .add(250).median(70).add(40).median(40).done();

        // Edge cases from sections 3 and 7
        new Run("one number").add(7).median(7).done();
        new Run("negative, odd sum").add(-1, 2).median(0.5).add(-4).median(-1).add(-2).median(-1.5).done();
        new Run("all equal").add(4).median(4).add(4).median(4).add(4).median(4).add(4).median(4).done();
        new Run("ascending").add(1).median(1).add(2).median(1.5).add(3).median(2).add(4).median(2.5).done();
        new Run("descending").add(4).median(4).add(3).median(3.5).add(2).median(3).add(1).median(2.5).done();
        new Run("extreme values").add(-100_000, 100_000).median(0).add(100_000).median(100_000).add(100_000).median(100_000).done();
        new Run("asking twice changes nothing").add(1, 5).median(3).median(3).add(6).median(5).median(5).done();
        new Run("many numbers before the first question").add(9, 1, 8, 2, 7, 3).median(5).done();

        // The guard
        mustReject("question before the first number", () -> new Run("guard").median());
        mustReject("value above 10^5", () -> new Run("guard").add(100_001));
        mustReject("value below -10^5", () -> new Run("guard").add(-100_001));
        mustReject("wrong expectation", () -> new Run("guard").add(1, 2).median(1));
        mustReject("too many calls", () -> new Run("guard").add(new int[MAX_CALLS + 1]));

        // Constraint extremes: every second call is a question; the reference is asked now and then
        Random random = new Random(20261222L);
        for (int shape = 0; shape < 5; shape++) {
            Run big = new Run("large input, shape " + shape);
            for (int i = 0; i < calls / 2; i++) {
                int num = switch (shape) {
                    case 0 -> i;                                    // ascending
                    case 1 -> MAX_VALUE - i;                        // descending: a sorted list shifts everything
                    case 2 -> random.nextInt(2 * MAX_VALUE + 1) - MAX_VALUE;
                    case 3 -> random.nextInt(100) == 0 ? random.nextInt(MAX_VALUE) : random.nextInt(101);
                    default -> i % 2 == 0 ? -MAX_VALUE : MAX_VALUE;
                };
                big.add(num);
                if (i % 97 == 0 || i == calls / 2 - 1) {
                    big.median();
                } else {
                    big.countCall();
                    big.finder.findMedian();
                }
            }
            big.done();
        }

        for (int t = 0; t < 3_000; t++) {
            Run run = new Run("random run " + t);
            int range = new int[] {2, 10, 150, MAX_VALUE}[t % 4];
            int length = 1 + random.nextInt(range == MAX_VALUE ? 12 : 60);
            for (int i = 0; i < length; i++) {
                run.add(random.nextInt(2 * range + 1) - range);
                if (random.nextInt(3) > 0) {
                    run.median();
                }
            }
            run.done();
        }
        System.out.println("PASS " + cases + " cases");
    }
}
