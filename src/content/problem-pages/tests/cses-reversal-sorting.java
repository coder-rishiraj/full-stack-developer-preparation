import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Reversal Sorting page (run by `npm run problems:verify`).
 * Many answers are valid, so the test never compares text. It reads the printed reversals, checks that there are at
 * most n of them with 1 <= a <= b <= n, carries them out, and checks that the array is sorted.
 * Carrying out 200,000 long reversals on a plain array would take too long. For these cases the test keeps the
 * array as a linked list of parts which are read forwards or backwards, and copies it now and then. This second way is compared
 * with the plain one on all small inputs. It shares no code with the page.
 * Slow rung: the program that works on the plain array (it has no method "split", "cutAt" or "splay") only gets
 * inputs with n up to 6,000, and larger ones if they need little work.
 */
class Tests {
    static int cases = 0;

    static String run(String input) throws Exception {
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.US_ASCII)));
            System.setOut(new PrintStream(buf, true, "US-ASCII"));
            Main.main(new String[0]);
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        return buf.toString("US-ASCII");
    }

    static void guard(int[] x) {
        int n = x.length;
        if (n < 1 || n > 200_000) throw new IllegalStateException("bad size: " + n);
        boolean[] seen = new boolean[n + 1];
        for (int v : x) {
            if (v < 1 || v > n || seen[v]) throw new IllegalStateException("not a permutation: " + v);
            seen[v] = true;
        }
    }

    /** Null if the output is a valid answer, otherwise what is wrong with it. */
    static String problem(int[] x, String output) {
        int n = x.length;
        String text = output.trim();
        String[] t = text.isEmpty() ? new String[0] : text.split("\\s+");
        if (t.length == 0) return "no output";
        int k = Integer.parseInt(t[0]);
        if (k < 0 || k > n) return k + " reversals for n = " + n;
        if (t.length != 1 + 2 * k) return "expected " + 2 * k + " positions, got " + (t.length - 1);
        int[][] ops = new int[k][];
        long work = 0;
        for (int i = 0; i < k; i++) {
            int a = Integer.parseInt(t[1 + 2 * i]), b = Integer.parseInt(t[2 + 2 * i]);
            if (a < 1 || a > b || b > n) return "bad reversal " + a + " " + b;
            ops[i] = new int[] {a, b};
            work += b - a;
        }
        int[] end = work < 100_000_000 ? plain(x, ops) : parts(x, ops);
        if (n <= 100 && !Arrays.equals(end, parts(x, ops))) throw new IllegalStateException("the two checks differ");
        for (int i = 0; i < n; i++) if (end[i] != i + 1) return "place " + (i + 1) + " holds " + end[i];
        return null;
    }

    static int[] plain(int[] x, int[][] ops) {
        int[] now = x.clone();
        for (int[] g : ops) {
            for (int l = g[0] - 1, r = g[1] - 1; l < r; l++, r--) {
                int h = now[l];
                now[l] = now[r];
                now[r] = h;
            }
        }
        return now;
    }

    /** A part of the array: length values from place start, walking in steps of +1 or -1. */
    static class Part {
        int start, step, length;
        Part next;

        Part(int start, int step, int length, Part next) {
            this.start = start;
            this.step = step;
            this.length = length;
            this.next = next;
        }
    }

    static int[] parts(int[] x, int[][] ops) {
        int[] now = x;
        Part head = new Part(0, 1, 0, new Part(0, 1, x.length, null));
        for (int i = 0; i < ops.length; i++) {
            Part before = cut(head, ops[i][0] - 1), last = cut(before, ops[i][1] - ops[i][0] + 1);
            Part behind = last.next, done = behind;
            for (Part p = before.next; p != behind; ) {             // turn the list around, and each part too
                Part next = p.next;
                p.start += p.step * (p.length - 1);
                p.step = -p.step;
                p.next = done;
                done = p;
                p = next;
            }
            before.next = done;
            if (i % 400 == 399 || i == ops.length - 1) {
                int[] fresh = new int[x.length];
                int size = 0;
                for (Part p = head.next; p != null; p = p.next) {
                    for (int k = 0; k < p.length; k++) fresh[size++] = now[p.start + k * p.step];
                }
                now = fresh;
                head.next = new Part(0, 1, x.length, null);
            }
        }
        return now;
    }

    /** The part that ends exactly k values behind the part from. Cuts a part if necessary. */
    static Part cut(Part from, int k) {
        Part p = from;
        while (k > 0) {
            p = p.next;
            if (p.length > k) {
                p.next = new Part(p.start + k * p.step, p.step, p.length - k, p.next);
                p.length = k;
            }
            k -= p.length;
        }
        return p;
    }

    static void check(int... x) throws Exception {
        guard(x);
        StringBuilder in = new StringBuilder().append(x.length).append('\n');
        for (int v : x) in.append(v).append(' ');
        String wrong = problem(x, run(in.append('\n').toString()));
        if (wrong != null) throw new AssertionError("n = " + x.length + (x.length < 20 ? " " + Arrays.toString(x) : "") + ": " + wrong);
        cases++;
    }

    static void refuse(int... x) throws Exception {
        try {
            check(x);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static void reject(int[] x, String output) {
        if (problem(x, output) == null) throw new AssertionError("a wrong answer was accepted: " + output);
    }

    /** All permutations of 1..n. */
    static void all(int[] x, int from) throws Exception {
        if (from == x.length) check(x.clone());
        for (int i = from; i < x.length; i++) {
            int h = x[from];
            x[from] = x[i];
            x[i] = h;
            all(x, from + 1);
            x[i] = x[from];
            x[from] = h;
        }
    }

    static int[] shuffled(Random random, int n) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            int j = random.nextInt(i + 1);
            x[i] = x[j];
            x[j] = i + 1;
        }
        return x;
    }

    /** 2, 4, 6, ... and then the odd numbers downwards: the next value always stands at the very end. */
    static int[] alwaysLast(int n) {
        int[] x = new int[n];
        int size = 0;
        for (int v = 2; v <= n; v += 2) x[size++] = v;
        for (int v = n % 2 == 1 ? n : n - 1; v >= 1; v -= 2) x[size++] = v;
        return x;
    }

    public static void main(String[] args) throws Exception {
        boolean quick = false;
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("split") || m.getName().equals("cutAt") || m.getName().equals("splay")) quick = true;
        }
        refuse(1, 1);
        refuse(0, 1);
        refuse(1, 3);
        refuse();
        int[] wrong = {2, 3, 1, 4};
        if (problem(wrong, "2\n1 3\n2 3\n") != null) throw new AssertionError("a valid answer was rejected");
        if (problem(wrong, "3\n1 2\n1 3\n1 2\n") == null) throw new AssertionError("a wrong answer was accepted");
        if (problem(wrong, "4\n1 3\n2 3\n4 4\n1 1\n") != null) throw new AssertionError("a valid answer was rejected");
        reject(wrong, "");
        reject(wrong, "0\n");
        reject(wrong, "1\n1 3\n");
        reject(wrong, "2\n1 3\n");
        reject(wrong, "2\n3 1\n2 3\n");
        reject(wrong, "2\n1 3\n2 5\n");
        reject(wrong, "5\n1 3\n2 3\n4 4\n1 1\n1 1\n");

        // Examples, dry runs and edge cases of the page, and the stored official tests with n = 10
        check(2, 3, 1, 4);
        check(4, 6, 2, 1, 5, 3);
        check(1);
        check(1, 2);
        check(2, 1);
        check(1, 2, 3, 4, 5);
        check(5, 4, 3, 2, 1);
        check(2, 1, 4, 3, 6, 5);
        check(2, 4, 6, 5, 3, 1);
        check(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        check(10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        check(6, 4, 8, 2, 10, 1, 9, 3, 5, 7);
        check(3, 7, 8, 10, 1, 6, 5, 2, 9, 4);

        for (int n = 1; n <= 7; n++) {
            int[] x = new int[n];
            for (int i = 0; i < n; i++) x[i] = i + 1;
            all(x, 0);
        }
        Random random = new Random(2075);
        for (int round = 0; round < 1000; round++) check(shuffled(random, 8 + random.nextInt(120)));
        check(shuffled(random, 6_000));
        check(alwaysLast(6_000));
        check(alwaysLast(5_999));

        // The largest size
        int n = 200_000;
        int[] sorted = new int[n], reversed = new int[n], swaps = new int[n], shifted = new int[n], oneOff = new int[n];
        for (int i = 0; i < n; i++) {
            sorted[i] = i + 1;
            reversed[i] = n - i;
            swaps[i] = i % 2 == 0 ? i + 2 : i;
            shifted[i] = (i + 1) % n + 1;                           // 2, 3, ..., n, 1
            oneOff[i] = i == 0 ? n : i;                             // n, 1, 2, ..., n - 1
        }
        check(sorted);
        check(reversed);
        check(swaps);
        if (quick) {
            check(shifted);
            check(oneOff);
            check(alwaysLast(n));
            check(shuffled(random, n));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
