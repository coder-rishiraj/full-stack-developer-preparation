import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Beautiful Permutation II page (run by `npm run problems:verify`).
 * There is one right answer. For n up to 10, the test goes through all permutations in lexicographic order and takes
 * the first beautiful one. For larger n, it uses its own search with a TreeSet of unused numbers, always the smallest
 * number first, with going back. This search leaves out only impossible beginnings, so it finds the smallest answer.
 * Slow rungs, found by the name of a method: "isBeautiful" (all permutations) gets n up to 10, "place" (search with
 * one recursive call per place) gets n up to 1,500.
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

    interface Action {
        void run() throws Exception;
    }

    static void mustReject(Action guarded) throws Exception {
        try {
            guarded.run();
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("the guard accepted an invalid test case");
    }

    /** The next permutation in lexicographic order, or false after the last one. */
    static boolean next(int[] p) {
        int i = p.length - 2;
        while (i >= 0 && p[i] > p[i + 1]) i--;
        if (i < 0) return false;
        int j = p.length - 1;
        while (p[j] < p[i]) j--;
        swap(p, i, j);
        for (int l = i + 1, r = p.length - 1; l < r; l++, r--) swap(p, l, r);
        return true;
    }

    static void swap(int[] p, int i, int j) {
        int t = p[i];
        p[i] = p[j];
        p[j] = t;
    }

    static boolean beautiful(int[] p) {
        for (int i = 1; i < p.length; i++) if (Math.abs(p[i] - p[i - 1]) == 1) return false;
        return true;
    }

    static int[] first(int n) {
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = i + 1;
        do {
            if (beautiful(p)) return p;
        } while (next(p));
        return null;
    }

    static int[] search(int n) {
        TreeSet<Integer> free = new TreeSet<>();
        for (int v = 1; v <= n; v++) free.add(v);
        int[] p = new int[n];
        int i = 0;
        Integer v = 1;
        while (i < n) {
            while (v != null && i > 0 && Math.abs(v - p[i - 1]) == 1) v = free.higher(v);
            if (v != null) {
                free.remove(v);
                p[i++] = v;
                v = free.isEmpty() ? null : free.first();
            } else {
                if (i == 0) return null;
                free.add(p[--i]);
                v = free.higher(p[i]);
            }
        }
        return p;
    }

    static void check(int n) throws Exception {
        if (n < 1 || n > 1000000) throw new IllegalStateException("bad n");
        int[] want = n <= 10 ? first(n) : search(n);
        String out = run(n + "\n").trim();
        cases++;
        if (want == null) {
            if (!out.equals("NO SOLUTION")) throw new AssertionError("n = " + n + ": there is no solution");
            return;
        }
        String[] parts = out.split("\\s+");
        if (parts.length != n) throw new AssertionError("n = " + n + ": " + out.substring(0, Math.min(40, out.length())));
        for (int i = 0; i < n; i++) {
            if (Integer.parseInt(parts[i]) != want[i]) throw new AssertionError("n = " + n + ": place " + (i + 1) + " is wrong");
        }
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    public static void main(String[] args) throws Exception {
        mustReject(() -> check(0));
        mustReject(() -> check(1000001));
        for (int n = 1; n <= 10; n++) {                     // the two references agree
            if (!java.util.Arrays.equals(first(n), search(n))) throw new IllegalStateException("bad reference");
        }
        if (first(3) != null || !java.util.Arrays.equals(first(5), new int[]{1, 3, 5, 2, 4})) throw new IllegalStateException("bad reference");
        for (int n = 1; n <= 10; n++) check(n);
        if (!has("isBeautiful")) {
            for (int n = 11; n <= 200; n++) check(n);
            for (int n = 1495; n <= 1500; n++) check(n);
            if (!has("place")) {
                for (int n = 99995; n <= 100000; n++) check(n);
                check(999998);
                check(1000000);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
