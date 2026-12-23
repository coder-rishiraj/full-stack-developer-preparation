import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the School Dance page (run by `npm run problems:verify`).
 * Any largest set of pairs is accepted: each pair must be in the input, nobody may appear twice, and the number
 * must be right. The right number comes from a table over all sets of girls (at most 12 girls), or from the way
 * the input was built.
 * Slow rung: the program that tries everything (a method "choose") only gets the inputs for which
 * (options of boy 1 + 1) * (options of boy 2 + 1) * ... is at most 300,000.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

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

    /** Refuses input that the statement does not allow. */
    static void valid(int n, int m, int[] ends) {
        if (n < 1 || n > 500 || m < 1 || m > 500) throw new IllegalStateException("bad n or m");
        if (ends.length % 2 != 0 || ends.length < 2 || ends.length > 2000) throw new IllegalStateException("bad k");
        for (int i = 0; i < ends.length; i += 2) {
            if (ends[i] < 1 || ends[i] > n || ends[i + 1] < 1 || ends[i + 1] > m) throw new IllegalStateException("bad pair");
        }
    }

    /** most[set] = the most pairs of the boys so far that use only girls of this set. */
    static int largest(int n, int m, int[] ends) {
        int[] most = new int[1 << m];
        for (int boy = 1; boy <= n; boy++) {
            int[] now = most.clone();
            for (int i = 0; i < ends.length; i += 2) {
                if (ends[i] != boy) continue;
                int girl = 1 << ends[i + 1] - 1;
                for (int set = 0; set < 1 << m; set++) {
                    if ((set & girl) != 0) now[set] = Math.max(now[set], most[set ^ girl] + 1);
                }
            }
            most = now;
        }
        return most[(1 << m) - 1];
    }

    static String wrong(int want, int n, int m, int[] ends, String output) {
        String[] got = output.trim().split("\\s+");
        if (!got[0].equals("" + want)) return got[0] + " pairs instead of " + want;
        if (got.length != 1 + 2 * want) return "wrong number of lines";
        Set<String> willing = new HashSet<>();
        for (int i = 0; i < ends.length; i += 2) willing.add(ends[i] + " " + ends[i + 1]);
        Set<String> boys = new HashSet<>(), girls = new HashSet<>();
        for (int i = 1; i < got.length; i += 2) {
            if (!willing.contains(got[i] + " " + got[i + 1])) return "not a potential pair: " + got[i] + " " + got[i + 1];
            if (!boys.add(got[i])) return "boy twice: " + got[i];
            if (!girls.add(got[i + 1])) return "girl twice: " + got[i + 1];
        }
        return null;
    }

    static void expect(int want, int n, int m, int... ends) throws Exception {
        valid(n, m, ends);
        if (m <= 12 && largest(n, m, ends) != want) throw new IllegalStateException("bad expected value");
        if (slow) {
            double leaves = 1;
            int[] options = new int[n + 1];
            for (int i = 0; i < ends.length; i += 2) options[ends[i]]++;
            for (int o : options) leaves *= o + 1;
            if (leaves > 300_000) return;
        }
        StringBuilder text = new StringBuilder().append(n).append(' ').append(m).append(' ').append(ends.length / 2).append('\n');
        for (int i = 0; i < ends.length; i += 2) text.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String output = run(text.toString()), problem = wrong(want, n, m, ends, output);
        if (problem != null) {
            String shown = ends.length <= 60 ? Arrays.toString(ends) + " printed " + output : "k = " + ends.length / 2;
            throw new AssertionError("n = " + n + ", m = " + m + ", " + shown + ": " + problem);
        }
        cases++;
    }

    static void refuse(int want, int n, int m, int... ends) throws Exception {
        try {
            expect(want, n, m, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + m + " " + Arrays.toString(ends));
    }

    /** `pairs` hidden pairs between shuffled boys and girls, plus random pairs that only involve the first `pairs` boys. */
    static int[] hidden(int n, int m, int k, int pairs, Random r) {
        int[] boys = shuffled(n, r), girls = shuffled(m, r), ends = new int[2 * k];
        for (int i = 0; i < k; i++) {
            ends[2 * i] = boys[i < pairs ? i : r.nextInt(pairs)];
            ends[2 * i + 1] = i < pairs ? girls[i] : 1 + r.nextInt(m);
        }
        for (int i = k - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            for (int e = 0; e < 2; e++) {
                int t = ends[2 * i + e];
                ends[2 * i + e] = ends[2 * j + e];
                ends[2 * j + e] = t;
            }
        }
        return ends;
    }

    static int[] shuffled(int n, Random r) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            int j = r.nextInt(i + 1);
            a[i] = a[j];
            a[j] = i + 1;
        }
        return a;
    }

    /** Boys 1..n-1 like girls b and b + 1, in this order, and boy n likes only girl 1: everybody has to change. */
    static int[] chain(int n) {
        int[] ends = new int[4 * n - 2];
        for (int b = 1; b < n; b++) {
            ends[4 * b - 4] = b;
            ends[4 * b - 3] = b;
            ends[4 * b - 2] = b;
            ends[4 * b - 1] = b + 1;
        }
        ends[4 * n - 4] = n;
        ends[4 * n - 3] = 1;
        return ends;
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) slow |= method.getName().equals("choose");
        refuse(1, 0, 1, 1, 1);
        refuse(0, 1, 1);
        refuse(1, 1, 1, 1, 2);
        refuse(1, 501, 1, 1, 1);
        refuse(2, 1, 2, 1, 1, 1, 2);                        // wrong expected value
        int[] two = {1, 1, 1, 2, 2, 1};
        for (String output : new String[] {"1\n1 1", "2\n1 1\n2 1", "2\n1 1\n1 2", "2\n1 1\n2 2", "2\n1 2"}) {
            if (wrong(2, 2, 2, two, output) == null) throw new AssertionError("a wrong answer was accepted: " + output);
        }
        if (wrong(2, 2, 2, two, "2\n2 1\n1 2\n") != null) throw new AssertionError("a right answer was refused");

        // Examples, dry runs, edge cases
        expect(2, 3, 2, 1, 1, 1, 2, 2, 1, 3, 1);
        expect(3, 4, 4, 1, 1, 1, 2, 2, 2, 2, 3, 3, 1, 4, 2);
        expect(1, 1, 1, 1, 1);
        expect(1, 1, 2, 1, 2);
        expect(1, 3, 1, 1, 1, 2, 1, 3, 1);
        expect(1, 1, 3, 1, 1, 1, 2, 1, 3);
        expect(1, 2, 2, 1, 1, 1, 1);
        expect(2, 3, 3, 2, 2, 3, 3);
        expect(2, 2, 2, 1, 1, 1, 2, 2, 1);
        expect(4, 4, 4, chain(4));

        Random r = new Random(45);
        for (int t = 0; t < 4000; t++) {
            int n = 1 + r.nextInt(6), m = 1 + r.nextInt(6), k = 1 + r.nextInt(12);
            int[] ends = new int[2 * k];
            for (int i = 0; i < k; i++) {
                ends[2 * i] = 1 + r.nextInt(n);
                ends[2 * i + 1] = 1 + r.nextInt(m);
            }
            expect(largest(n, m, ends), n, m, ends);
        }
        for (int t = 0; t < 200; t++) {
            int n = 1 + r.nextInt(80), m = 1 + r.nextInt(12), k = 1 + r.nextInt(200);
            int[] ends = new int[2 * k];
            for (int i = 0; i < k; i++) {
                ends[2 * i] = 1 + r.nextInt(n);
                ends[2 * i + 1] = 1 + r.nextInt(m);
            }
            expect(largest(n, m, ends), n, m, ends);
        }
        // The largest inputs
        for (int t = 0; t < 30; t++) {
            int pairs = 300 + r.nextInt(201);
            expect(pairs, 500, 500, hidden(500, 500, 1000, pairs, r));
        }
        expect(500, 500, 500, chain(500));
        int[] same = new int[2000], full = new int[2 * 31 * 31];
        for (int i = 0; i < 1000; i++) {
            same[2 * i] = 500;
            same[2 * i + 1] = 500;
        }
        expect(1, 500, 500, same);
        for (int i = 0; i < 31 * 31; i++) {
            full[2 * i] = 1 + i / 31;
            full[2 * i + 1] = 1 + i % 31;
        }
        expect(31, 31, 31, full);
        System.out.println("PASS " + cases + " cases");
    }
}
