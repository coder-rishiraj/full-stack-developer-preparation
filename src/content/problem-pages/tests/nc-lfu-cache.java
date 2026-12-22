import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * Tests for every "class LFUCache" on the LFU Cache page (run by `npm run problems:verify`).
 *
 * Every call goes to the cache under test and to a reference that follows the statement's definition:
 * plain arrays indexed by key, and a scan over all keys to find the victim. In the large cases the
 * reference finds the victim with a lazily cleaned priority queue instead; in the small cases both ways
 * must agree. After each case the cache's own collections must hold at most `capacity` elements.
 *
 * Slow rungs: approach 1 looks at up to `capacity` entries per eviction. They are recognised by a helper
 * method whose name starts with "scanFor", and their largest cases use the full capacity but only
 * 20,000 calls instead of 200,000, so that every block finishes in a few seconds.
 */
class Tests {
    static final int MAX_CAPACITY = 10_000;
    static final int MAX_KEY = 100_000;
    static final int MAX_VALUE = 1_000_000_000;
    static final int MAX_CALLS = 200_000;
    static int cases = 0;

    /** One cache under test, driven in lockstep with the reference. */
    static final class Run {
        final String label;
        final int capacity;
        final LFUCache cache;
        final int[] value;                  // reference: -1 means "not in the cache"
        final int[] uses;                   // reference: uses since the key was inserted
        final int[] lastUse;                // reference: number of the last call that used the key
        final PriorityQueue<long[]> queue = new PriorityQueue<>(
                (a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        int size = 0;
        int calls = 0;

        Run(String label, int capacity, int maxKey) {
            if (capacity < 1 || capacity > MAX_CAPACITY) {
                throw new IllegalStateException(label + ": bad test case, capacity " + capacity);
            }
            this.label = label;
            this.capacity = capacity;
            this.cache = new LFUCache(capacity);
            this.value = new int[maxKey + 1];
            Arrays.fill(value, -1);
            this.uses = new int[maxKey + 1];
            this.lastUse = new int[maxKey + 1];
        }

        void guard(int key) {
            if (key < 0 || key > MAX_KEY || key >= value.length) {
                throw new IllegalStateException(label + ": bad test case, key " + key);
            }
            if (++calls > MAX_CALLS) {
                throw new IllegalStateException(label + ": bad test case, more than 2*10^5 calls");
            }
        }

        void use(int key) {
            uses[key]++;
            lastUse[key] = calls;
            queue.add(new long[] {uses[key], calls, key});
        }

        int victim() {
            int fast;
            do {
                fast = (int) queue.peek()[2];
                if (value[fast] == -1 || lastUse[fast] != queue.peek()[1]) {
                    queue.poll();
                    fast = -1;
                }
            } while (fast == -1);
            if (value.length <= 200) {
                int slow = -1;
                for (int k = 0; k < value.length; k++) {
                    if (value[k] != -1 && (slow == -1 || uses[k] < uses[slow]
                            || (uses[k] == uses[slow] && lastUse[k] < lastUse[slow]))) {
                        slow = k;
                    }
                }
                if (slow != fast) {
                    throw new IllegalStateException(label + ": the two references disagree");
                }
            }
            return fast;
        }

        Run put(int key, int val) {
            guard(key);
            if (val < 0 || val > MAX_VALUE) {
                throw new IllegalStateException(label + ": bad test case, value " + val);
            }
            if (value[key] == -1) {
                if (size == capacity) {
                    int out = victim();
                    value[out] = -1;
                    uses[out] = 0;
                    size--;
                }
                size++;
            }
            value[key] = val;
            use(key);
            cache.put(key, val);
            return this;
        }

        Run get(int key) {
            guard(key);
            int expected = value[key];
            if (expected != -1) {
                use(key);
            }
            int got = cache.get(key);
            if (got != expected) {
                throw new AssertionError(label + ": call " + calls + ", get(" + key + ") expected "
                        + expected + " but got " + got);
            }
            return this;
        }

        Run get(int key, int expected) {
            guard(key);
            calls--;
            if (value[key] != expected) {
                throw new IllegalStateException(label + ": bad test case, get(" + key + ") should be " + value[key]);
            }
            return get(key);
        }

        void done() {
            for (Field field : LFUCache.class.getDeclaredFields()) {
                try {
                    field.setAccessible(true);
                    Object held = field.get(cache);
                    int n = held instanceof Map ? ((Map<?, ?>) held).size()
                            : held instanceof Collection ? ((Collection<?>) held).size() : 0;
                    if (n > capacity) {
                        throw new AssertionError(label + ": field " + field.getName() + " holds " + n
                                + " elements, more than the capacity " + capacity);
                    }
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
            cases++;
        }
    }

    static Run run(String label, int capacity) {
        return new Run(label, capacity, 100);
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
        for (Method m : LFUCache.class.getDeclaredMethods()) {
            slow |= m.getName().startsWith("scanFor");
        }
        int calls = slow ? 20_000 : MAX_CALLS;

        // Section 1: the official example, also every dry run
        run("official example", 2).put(1, 1).put(2, 2).get(1, 1).put(3, 3).get(2, -1).get(3, 3).put(4, 4)
                .get(1, -1).get(3, 3).get(4, 4).done();

        // Edge cases from sections 3 and 7
        run("capacity 1", 1).put(1, 10).get(1, 10).get(1, 10).put(2, 20).get(1, -1).get(2, 20).done();
        run("update at full capacity evicts nothing", 2).put(1, 1).put(2, 2).put(2, 20).get(1, 1).get(2, 20).done();
        run("an update is a use", 2).put(1, 1).put(2, 2).put(1, 10).put(3, 3).get(2, -1).get(1, 10).get(3, 3).done();
        run("a tie goes to the least recently used", 2).put(1, 1).put(2, 2).get(2, 2).get(1, 1).put(3, 3)
                .get(2, -1).get(1, 1).get(3, 3).done();
        run("count beats recency", 2).put(1, 1).get(1, 1).put(2, 2).put(3, 3).get(2, -1).get(1, 1).get(3, 3).done();
        run("an evicted key starts again at 1", 2).put(1, 1).get(1, 1).put(2, 2).get(2, 2).get(2, 2).put(3, 3)
                .put(1, 100).get(3, -1).put(4, 4).get(1, -1).get(2, 2).get(4, 4).done();
        run("a miss changes nothing", 2).put(1, 1).put(2, 2).get(9, -1).put(3, 3).get(1, -1).get(2, 2).done();
        run("the smallest count jumps back to 1", 2).put(1, 1).get(1, 1).get(1, 1).put(2, 2).get(2, 2).get(2, 2)
                .put(3, 3).get(1, -1).put(4, 4).get(3, -1).get(2, 2).get(4, 4).done();
        run("key 0 and value 0", 1).get(0, -1).put(0, 0).get(0, 0).put(5, 5).get(0, -1).done();
        run("never full", 3).put(1, 1).put(2, 2).get(1, 1).get(2, 2).get(3, -1).done();
        run("largest value", 1).put(100, MAX_VALUE).get(100, MAX_VALUE).done();

        // The guard
        mustReject("capacity 0", () -> run("guard", 0));
        mustReject("capacity too large", () -> run("guard", MAX_CAPACITY + 1));
        mustReject("negative key", () -> run("guard", 1).put(-1, 1));
        mustReject("key too large", () -> new Run("guard", 1, MAX_KEY + 1).get(MAX_KEY + 1));
        mustReject("negative value", () -> run("guard", 1).put(1, -1));
        mustReject("value too large", () -> run("guard", 1).put(1, MAX_VALUE + 1));
        mustReject("wrong expectation", () -> run("guard", 1).put(1, 5).get(1, 6));
        mustReject("too many calls", () -> {
            Run r = run("guard", 1);
            for (int i = 0; i <= MAX_CALLS; i++) {
                r.get(1);
            }
        });

        // Constraint extremes
        Run cycle = new Run("largest capacity, every put evicts", MAX_CAPACITY, MAX_KEY);
        for (int i = 0; i < calls; i++) {
            cycle.put(i % (MAX_KEY + 1), i % (MAX_VALUE + 1));
        }
        cycle.done();
        Run hits = new Run("largest capacity, full, then only hits", MAX_CAPACITY, MAX_KEY);
        for (int i = 0; i < calls; i++) {
            if (i < MAX_CAPACITY) {
                hits.put(i, MAX_VALUE - i);
            } else {
                hits.get(i % MAX_CAPACITY);
            }
        }
        hits.done();
        Run one = new Run("capacity 1, 2*10^5 calls", 1, MAX_KEY);
        for (int i = 0; i < MAX_CALLS / 2; i++) {
            one.put(i % (MAX_KEY + 1), i).get(i % (MAX_KEY + 1));
        }
        one.done();
        Run single = new Run("one key used 2*10^5 times", 2, 100);
        single.put(1, 1);
        for (int i = 1; i < MAX_CALLS - 3; i++) {
            single.get(1);
        }
        single.put(2, 2).put(3, 3).get(1).done();

        Random random = new Random(20261222L);
        randomRun(random, "large random, many hits", MAX_CAPACITY, MAX_CAPACITY + MAX_CAPACITY / 4, calls);
        randomRun(random, "large random, all keys", MAX_CAPACITY, MAX_KEY, calls);
        randomRun(random, "small cache, all keys", 50, MAX_KEY, MAX_CALLS);
        for (int t = 0; t < 3_000; t++) {
            int capacity = 1 + random.nextInt(8);
            randomRun(random, "random run " + t, capacity, capacity + random.nextInt(5), 1 + random.nextInt(150));
        }

        System.out.println("PASS " + cases + " cases");
    }

    static void randomRun(Random random, String label, int capacity, int maxKey, int calls) {
        Run run = new Run(label, capacity, maxKey);
        for (int i = 0; i < calls; i++) {
            int key = random.nextInt(maxKey + 1);
            if (random.nextInt(4) == 0) {   // favour a few keys, so that some are used often
                key = random.nextInt(Math.min(4, maxKey + 1));
            }
            if (random.nextBoolean()) {
                run.put(key, random.nextInt(10) == 0 ? (random.nextBoolean() ? 0 : MAX_VALUE) : random.nextInt(1000));
            } else {
                run.get(key);
            }
        }
        run.done();
    }
}
