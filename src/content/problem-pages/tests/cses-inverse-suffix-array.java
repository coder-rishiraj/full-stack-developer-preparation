import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Inverse Suffix Array page (run by `npm run problems:verify`).
 * Any valid string is accepted, so the tests judge by the rules and never compare text. Up to 2,000 letters,
 * neighbouring suffixes of the answer are compared letter by letter. For longer ones, two neighbours must have
 * different letters in the right order, or equal letters and rests in the right order.
 * "-1" is only accepted if more than 26 letters are needed. For all orders up to 5 places, the number of letters
 * that this judge asks for is compared with a search through all strings.
 * Slow rungs are found by the name of a helper method: "tryAll" (all strings) gets at most 6 places, and 7 in a few
 * cases; "search" (a scan for each lookup) at most 5,000.
 */
class Tests {
    static int cases = 0;
    static int longest = 100_000;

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
        return buf.toString("US-ASCII").trim();
    }

    /** All strings over the first `letters` letters with this length. */
    static String[] all(int letters, int length) {
        String[] out = new String[(int) Math.round(Math.pow(letters, length))];
        for (int code = 0; code < out.length; code++) {
            char[] t = new char[length];
            for (int i = 0, rest = code; i < length; i++, rest /= letters) t[i] = (char) ('a' + rest % letters);
            out[code] = new String(t);
        }
        return out;
    }

    static String random(Random random, int n, int letters) {
        char[] t = new char[n];
        for (int i = 0; i < n; i++) t[i] = (char) ('a' + random.nextInt(letters));
        return new String(t);
    }

    static String fibonacci(int n) {
        String a = "a", b = "ab";
        while (b.length() < n) {
            String next = b + a;
            a = b;
            b = next;
        }
        return b.substring(0, n);
    }

    static int[] rankOf(int[] order) {
        int n = order.length;
        if (n < 1 || n > 100_000) throw new IllegalStateException("bad length: " + n);
        int[] rank = new int[n + 2];
        for (int j = 0; j < n; j++) {
            if (order[j] < 1 || order[j] > n || rank[order[j]] != 0) throw new IllegalStateException("not a permutation");
            rank[order[j]] = j + 1;
        }
        return rank;
    }

    static int lettersNeeded(int[] order) {
        int[] rank = rankOf(order);
        int letters = 1;
        for (int j = 1; j < order.length; j++) if (rank[order[j - 1] + 1] > rank[order[j] + 1]) letters++;
        return letters;
    }

    /** Null if the string has this suffix array, otherwise what is wrong. */
    static String problem(String s, int[] order) {
        int n = order.length;
        if (s.length() != n) return "wrong length " + s.length();
        for (char c : s.toCharArray()) if (c < 'a' || c > 'z') return "bad letter";
        int[] rank = rankOf(order);
        for (int j = 1; j < n; j++) {
            int a = order[j - 1], b = order[j];
            boolean right;
            if (n <= 2_000) right = s.substring(a - 1).compareTo(s.substring(b - 1)) < 0;
            else right = s.charAt(a - 1) < s.charAt(b - 1) || s.charAt(a - 1) == s.charAt(b - 1) && rank[a + 1] < rank[b + 1];
            if (!right) return "suffix " + a + " is not smaller than suffix " + b;
        }
        return null;
    }

    static void check(int... order) throws Exception {
        boolean possible = lettersNeeded(order) <= 26;
        int n = order.length;
        if (n > longest) return;
        StringBuilder in = new StringBuilder().append(n).append('\n');
        for (int v : order) in.append(v).append(' ');
        String got = run(in.append('\n').toString());
        String name = Arrays.toString(Arrays.copyOf(order, Math.min(n, 30))) + " (" + n + " places)";
        if (got.equals("-1")) {
            if (possible) throw new AssertionError(name + ": got -1, but there is a string");
        } else {
            if (!possible) throw new AssertionError(name + ": expected -1");
            String wrong = problem(got, order);
            if (wrong != null) throw new AssertionError(name + ": " + wrong);
        }
        cases++;
    }

    static void refuse(int... order) throws Exception {
        try {
            check(order);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] suffixArray(String s) {
        Integer[] start = new Integer[s.length()];
        for (int i = 0; i < start.length; i++) start[i] = i + 1;
        Arrays.sort(start, (a, b) -> {
            if (a.equals(b)) return 0;
            int i = a - 1, k = b - 1, n = s.length();
            while (i < n && k < n && s.charAt(i) == s.charAt(k)) {
                i++;
                k++;
            }
            return i == n ? -1 : k == n ? 1 : s.charAt(i) - s.charAt(k);
        });
        int[] order = new int[start.length];
        for (int i = 0; i < order.length; i++) order[i] = start[i];
        return order;
    }

    /** Even or odd places downwards to 1 or 2, then the others upwards: every place needs its own letter. */
    static int[] zigzag(int n) {
        int[] order = new int[n];
        int size = 0;
        for (int v = n - 1; v >= 1; v -= 2) order[size++] = v;
        for (int v = n % 2 == 0 ? 2 : 1; v <= n; v += 2) order[size++] = v;
        return order;
    }

    static int[] shuffled(Random random, int n) {
        int[] order = new int[n];
        for (int i = 0; i < n; i++) {
            int j = random.nextInt(i + 1);
            order[i] = order[j];
            order[j] = i + 1;
        }
        return order;
    }

    /** Calls check for all permutations. */
    static void permutations(int[] order, int from) throws Exception {
        if (from == order.length) {
            check(order.clone());
            return;
        }
        for (int i = from; i < order.length; i++) {
            swap(order, from, i);
            permutations(order, from + 1);
            swap(order, from, i);
        }
    }

    static void swap(int[] order, int i, int j) {
        int v = order[i];
        order[i] = order[j];
        order[j] = v;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("tryAll")) longest = 7;
            if (m.getName().equals("search")) longest = 5_000;
        }
        refuse();
        refuse(1, 1);
        refuse(0, 1);
        refuse(1, 3);
        // The judge itself: the fewest letters for each order, found with all strings
        for (int n = 1; n <= 5; n++) {
            for (int letters = 1; letters <= n; letters++) {
                for (String s : all(letters, n)) {
                    int[] order = suffixArray(s);
                    if (lettersNeeded(order) > letters) throw new IllegalStateException("the judge asks for too many letters: " + s);
                    if (problem(s, order) != null) throw new IllegalStateException("the judge refuses a right string: " + s);
                }
            }
        }
        if (problem("abab", new int[] {1, 3, 2, 4}) == null) throw new IllegalStateException("the judge accepts a wrong string");

        // Examples, dry runs and edge cases
        check(4, 1, 3, 5, 6, 7, 2);
        check(3, 1, 4, 2);
        check(3, 1, 2);
        check(6, 4, 2, 1, 5, 3);
        check(1);
        check(1, 2);
        check(2, 1);
        check(4, 3, 2, 1);
        check(1, 2, 3, 4);
        check(4, 2, 1, 3, 5);
        for (int n = 1; n <= 60; n++) check(zigzag(n));
        if (lettersNeeded(zigzag(26)) != 26 || lettersNeeded(zigzag(27)) != 27) throw new IllegalStateException("bad zigzag");
        // Stored official tests
        check(11, 1, 5, 12, 6, 4, 3, 10, 7, 9, 2, 8);
        check(new int[] {79, 70, 25, 62, 21, 73, 33, 71, 23, 65, 10, 99, 80, 74, 94, 6, 40, 8, 77, 92, 96, 100, 56, 18, 84,
            28, 54, 95, 50, 58, 90, 93, 89, 67, 86, 2, 39, 16, 3, 66, 35, 7, 72, 1, 20, 24, 85, 14, 22, 75,
            43, 60, 97, 26, 83, 47, 59, 29, 17, 48, 45, 91, 78, 51, 5, 30, 9, 49, 88, 82, 69, 31, 19, 41, 68,
            34, 98, 32, 55, 15, 42, 61, 44, 81, 64, 87, 27, 13, 53, 76, 11, 12, 63, 57, 4, 36, 52, 38, 46, 37});
        check(new int[] {73, 9, 2, 83, 87, 5, 48, 29, 12, 74, 66, 82, 26, 58, 6, 21, 91, 89, 61, 19, 38, 40, 1, 78, 46, 92,
            28, 95, 10, 47, 15, 32, 44, 65, 90, 27, 14, 50, 59, 85, 96, 3, 80, 23, 7, 20, 31, 62, 51, 72, 57,
            13, 68, 86, 37, 49, 97, 100, 4, 81, 60, 18, 36, 70, 93, 75, 94, 56, 42, 98, 39, 67, 63, 16, 25,
            43, 71, 33, 88, 45, 22, 30, 99, 24, 77, 84, 79, 69, 53, 8, 64, 17, 55, 76, 52, 34, 11, 35, 41, 54});

        for (int n = 1; n <= 6; n++) {
            int[] order = new int[n];
            for (int i = 0; i < n; i++) order[i] = i + 1;
            permutations(order, 0);
        }
        Random random = new Random(3225);
        if (longest > 7) {
            for (int round = 0; round < 600; round++) {
                check(shuffled(random, 1 + random.nextInt(80)));
                check(suffixArray(random(random, 1 + random.nextInt(200), 1 + random.nextInt(26))));
            }
            check(suffixArray(fibonacci(1_000)));
        }
        for (int n : new int[] {5_000, 100_000}) {
            if (n > longest) break;
            for (int letters : new int[] {2, 26}) check(suffixArray(random(random, n, letters)));
            check(shuffled(random, n));
            check(zigzag(n));
            int[] down = new int[n], up = new int[n], pairs = new int[n];
            for (int i = 0; i < n; i++) {
                up[i] = i + 1;                              // aaa…ab
                down[i] = n - i;                            // aaa…a
                pairs[i] = i < n / 2 ? n - 1 - 2 * i : 2 * n - 2 * i;   // abab…ab
            }
            check(up);
            check(down);
            check(pairs);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
