import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the List Removals page (run by `npm run problems:verify`).
 * Small lists are played with an ArrayList. For large lists the test chooses the order in which the places
 * are removed, and computes the positions from it with a merge sort. That shares no code with the page.
 * Slow rung: the program that walks along the marks (method "walk") only gets lists with up to 5,000 elements.
 * The program that shifts an array needs about 2 seconds of the test time for n = 200,000 and position 1 only.
 */
class Tests {
    static int cases = 0;
    static int largest = 200_000;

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

    static void guard(int[] x, int[] p) {
        int n = x.length;
        if (n < 1 || n > 200_000 || p.length != n) throw new IllegalStateException("bad size: " + n + " " + p.length);
        for (int v : x) if (v < 1 || v > 1_000_000_000) throw new IllegalStateException("bad value: " + v);
        for (int i = 0; i < n; i++) if (p[i] < 1 || p[i] > n - i) throw new IllegalStateException("bad position: " + p[i]);
    }

    static void compare(int[] x, int[] p, int[] want) throws Exception {
        guard(x, p);
        if (x.length > largest) return;
        StringBuilder in = new StringBuilder().append(x.length).append('\n');
        for (int v : x) in.append(v).append(' ');
        in.append('\n');
        for (int v : p) in.append(v).append(' ');
        in.append('\n');
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("n = " + x.length + ", removal " + (i + 1) + ": expected " + want[i] + " but got " + got[i]);
            }
        }
        cases++;
    }

    static int[] play(int[] x, int[] p) {
        List<Integer> list = new ArrayList<>();
        for (int v : x) list.add(v);
        int[] out = new int[p.length];
        for (int i = 0; i < p.length; i++) out[i] = list.remove(p[i] - 1);
        return out;
    }

    static void check(int[] x, int[] p) throws Exception {
        guard(x, p);
        compare(x, p, play(x, p));
    }

    static void check(int[] x, int[] p, int... expected) throws Exception {
        guard(x, p);
        if (!java.util.Arrays.equals(play(x, p), expected)) throw new IllegalStateException("bad expected values");
        compare(x, p, expected);
    }

    /** order[k] = the place (from 1) that is removed in turn k. Position = place - smaller places removed before. */
    static void checkOrder(int[] x, int[] order) throws Exception {
        int n = x.length;
        int[] p = new int[n], want = new int[n], ids = new int[n];
        for (int k = 0; k < n; k++) {
            p[k] = order[k];
            want[k] = x[order[k] - 1];
            ids[k] = k;
        }
        sortAndCount(order, ids, new int[n], 0, n, p);
        if (n <= 5000 && !java.util.Arrays.equals(play(x, p), want)) throw new IllegalStateException("the reference is wrong");
        compare(x, p, want);
    }

    static void sortAndCount(int[] order, int[] ids, int[] help, int l, int r, int[] p) {
        if (r - l < 2) return;
        int mid = (l + r) / 2;
        sortAndCount(order, ids, help, l, mid, p);
        sortAndCount(order, ids, help, mid, r, p);
        int i = l, j = mid, to = l;
        while (i < mid || j < r) {
            if (j == r || i < mid && order[ids[i]] < order[ids[j]]) {
                help[to++] = ids[i++];
            } else {
                p[ids[j]] -= i - l;
                help[to++] = ids[j++];
            }
        }
        System.arraycopy(help, l, ids, l, r - l);
    }

    static void refuse(int[] x, int[] p) throws Exception {
        try {
            check(x, p);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] values(Random random, int n, int most) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
        return x;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("walk")) largest = 5_000;
        refuse(new int[] {1, 2}, new int[] {3, 1});
        refuse(new int[] {1, 2}, new int[] {1, 2});
        refuse(new int[] {1, 2}, new int[] {0, 1});
        refuse(new int[] {1, 2}, new int[] {1});
        refuse(new int[] {0}, new int[] {1});
        refuse(new int[] {1_000_000_001}, new int[] {1});
        refuse(new int[0], new int[0]);

        // Examples, dry runs and edge cases of the page
        check(new int[] {2, 6, 1, 4, 2}, new int[] {3, 1, 3, 1, 1}, 1, 2, 2, 6, 4);
        check(new int[] {10, 20, 30, 40, 50, 60, 70, 80}, new int[] {2, 2, 2, 4, 1, 3, 1, 1}, 20, 30, 40, 70, 10, 80, 50, 60);
        check(new int[] {7}, new int[] {1}, 7);
        check(new int[] {10, 20, 30, 40}, new int[] {1, 1, 1, 1}, 10, 20, 30, 40);
        check(new int[] {10, 20, 30, 40}, new int[] {4, 3, 2, 1}, 40, 30, 20, 10);
        check(new int[] {10, 20, 30, 40, 50, 60}, new int[] {6, 1, 2, 3, 2, 1}, 60, 10, 30, 50, 40, 20);
        check(new int[] {5, 5, 5}, new int[] {2, 2, 1}, 5, 5, 5);
        check(new int[] {1_000_000_000, 1, 1_000_000_000}, new int[] {3, 2, 1}, 1_000_000_000, 1, 1_000_000_000);
        // The stored official tests
        check(new int[] {2, 4, 9, 7, 3, 1, 1, 2, 6, 4}, new int[] {1, 7, 6, 6, 6, 3, 1, 2, 1, 1}, 2, 2, 1, 6, 4, 7, 4, 3, 9, 1);
        check(new int[] {6, 7, 10, 2, 6, 1, 2, 6, 4, 6}, new int[] {1, 5, 7, 7, 3, 3, 4, 2, 2, 1}, 6, 1, 4, 6, 2, 6, 6, 10, 2, 7);
        check(new int[] {10, 1, 3, 10, 6, 10, 2, 2, 2, 10}, new int[] {2, 3, 7, 6, 5, 4, 1, 2, 2, 1}, 1, 10, 2, 2, 2, 10, 10, 6, 10, 3);
        check(new int[] {1, 8, 7, 1, 3, 2, 2, 7, 9, 9}, new int[] {7, 7, 4, 1, 4, 2, 1, 1, 2, 1}, 2, 7, 1, 1, 2, 7, 8, 3, 9, 9);
        check(new int[] {1, 3, 10, 1, 1, 2, 9, 6, 2, 1}, new int[] {2, 1, 4, 3, 4, 4, 4, 1, 2, 1}, 3, 1, 2, 1, 6, 2, 1, 10, 9, 1);
        check(new int[] {5}, new int[] {1}, 5);

        // Every possible sequence of positions for up to 6 elements
        for (int n = 1; n <= 6; n++) {
            int[] x = new int[n], p = new int[n];
            int all = 1;
            for (int i = 0; i < n; i++) {
                x[i] = 11 * (i + 1);
                all *= n - i;
            }
            for (int code = 0; code < all; code++) {
                int rest = code;
                for (int i = 0; i < n; i++) {
                    p[i] = 1 + rest % (n - i);
                    rest /= n - i;
                }
                check(x, p);
            }
        }
        // Random lists of every small length, and around squares and powers of two
        Random random = new Random(1749);
        int[] sizes = new int[92];
        for (int i = 0; i < 80; i++) sizes[i] = i + 1;
        int[] more = {99, 100, 101, 120, 121, 127, 128, 129, 1023, 1024, 1025, 5000};
        System.arraycopy(more, 0, sizes, 80, 12);
        for (int n : sizes) {
            for (int most : new int[] {3, 1_000_000_000}) {
                int[] p = new int[n];
                for (int i = 0; i < n; i++) p[i] = 1 + random.nextInt(n - i);
                check(values(random, n, most), p);
            }
        }
        // Large lists: always the first, always the last, random order
        for (int kind = 0; kind < 4; kind++) {
            int n = kind == 2 ? 131_072 : kind == 3 ? 100_000 : 200_000;
            int[] order = new int[n];
            for (int i = 0; i < n; i++) order[i] = kind == 1 ? n - i : i + 1;
            if (kind >= 2) {
                for (int i = n - 1; i > 0; i--) {
                    int j = random.nextInt(i + 1), h = order[i];
                    order[i] = order[j];
                    order[j] = h;
                }
            }
            checkOrder(values(random, n, 1_000_000_000), order);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
