import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/**
 * Tests for every "class MyCircularQueue" on the Design Circular Queue page (run by
 * `npm run problems:verify`). Every call is checked against java.util.ArrayDeque with a capacity.
 */
class Tests {
    static final int MAX_CALLS = 3000;
    static int cases = 0;

    /** One queue under test, driven in lockstep with a reference. After each change all getters are compared. */
    static final class Run {
        final String label;
        final int k;
        final MyCircularQueue queue;
        final Deque<Integer> reference = new ArrayDeque<>();
        int calls = 0;

        Run(String label, int k) {
            if (k < 1 || k > 1000) throw new IllegalArgumentException(label + ": bad k = " + k);
            this.label = label;
            this.k = k;
            queue = new MyCircularQueue(k);
        }

        void same(String call, Object got, Object want) {
            if (++calls > MAX_CALLS) throw new IllegalArgumentException(label + ": more than 3000 calls");
            if (!got.equals(want)) throw new AssertionError(label + ", k = " + k + ", call " + calls + " " + call + ": expected " + want + " but got " + got);
        }

        Run add(int value) {
            if (value < 0 || value > 1000) throw new IllegalArgumentException(label + ": bad value " + value);
            boolean want = reference.size() < k;
            if (want) reference.addLast(value);
            same("enQueue(" + value + ")", queue.enQueue(value), want);
            return this;
        }

        Run remove() {
            boolean want = reference.pollFirst() != null;
            same("deQueue()", queue.deQueue(), want);
            return this;
        }

        Run look() {
            same("Front()", queue.Front(), reference.isEmpty() ? -1 : reference.peekFirst());
            same("Rear()", queue.Rear(), reference.isEmpty() ? -1 : reference.peekLast());
            same("isEmpty()", queue.isEmpty(), reference.isEmpty());
            same("isFull()", queue.isFull(), reference.size() == k);
            return this;
        }

        void done() {
            cases++;
        }
    }

    public static void main(String[] args) {
        for (int bad : new int[] {0, 1001}) {
            boolean rejected = false;
            try {
                new Run("guard", bad);
            } catch (IllegalArgumentException e) {
                rejected = true;
            }
            if (!rejected) throw new AssertionError("invalid k accepted: " + bad);
        }

        // Example 1, exactly as in the statement
        MyCircularQueue q = new MyCircularQueue(3);
        String got = q.enQueue(1) + " " + q.enQueue(2) + " " + q.enQueue(3) + " " + q.enQueue(4) + " " + q.Rear() + " "
                + q.isFull() + " " + q.deQueue() + " " + q.enQueue(4) + " " + q.Rear();
        if (!got.equals("true true true false 3 true true true 4")) throw new AssertionError("Example 1: " + got);
        cases++;

        // Example 2 and the edge cases of sections 3 and 7
        new Run("k = 1", 1).look().remove().look().add(5).look().add(6).look().remove().look().add(6).look().done();
        new Run("empty", 3).remove().look().remove().look().done();
        new Run("full", 3).add(1).add(2).add(3).add(4).look().done();
        new Run("rounds", 2).add(1).add(2).remove().add(3).remove().add(4).remove().add(5).look().done();
        new Run("reuse", 2).add(1).remove().add(2).look().done();
        new Run("zero is a value", 2).add(0).look().add(0).look().remove().look().done();

        // Extremes: largest k, and 3000 calls
        Run large = new Run("largest", 1000);
        for (int i = 0; i < 1001; i++) large.add(i % 1001);
        large.look();
        for (int i = 0; i < 995; i++) large.remove().add(i);
        large.look().done();
        Run additions = new Run("3000 calls, k = 1", 1);
        for (int i = 0; i < 1500; i++) additions.add(i % 1001).remove();
        additions.done();

        Random random = new Random(622);
        for (int round = 0; round < 2000; round++) {
            Run run = new Run("random " + round, 1 + random.nextInt(round % 10 == 0 ? 50 : 6));
            int bias = 2 + random.nextInt(7);
            for (int i = 0; i < 100; i++) {
                if (random.nextInt(10) < bias) run.add(random.nextInt(1001));
                else run.remove();
                run.look();
            }
            run.done();
        }
        System.out.println("PASS " + cases + " cases");
    }
}
