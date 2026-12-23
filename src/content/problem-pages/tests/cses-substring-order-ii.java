import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Substring Order II page (run by `npm run problems:verify`).
 * Every answer is judged without sorted suffixes: a Z function compares the answer with each suffix, and this gives
 * the number of smaller substrings and the number of copies. The k-th place must lie among the copies.
 * For short strings, a sorted list of all substrings is compared too, for every legal k.
 * Slow rungs are found by the name of a helper method: "writeAll" (all substrings) gets at most 300 letters,
 * "keep" (list of starts) gets strings with many repetitions only if k is at most 20 million.
 */
class Tests {
    static int cases = 0;
    static int longest = 100_000;
    static boolean slowIfRepeated = false;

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

    static void guard(String s, long k) {
        int n = s.length();
        if (n < 1 || n > 100_000) throw new IllegalStateException("bad length: " + n);
        for (char c : s.toCharArray()) if (c < 'a' || c > 'z') throw new IllegalStateException("bad letter: " + c);
        if (k < 1 || k > (long) n * (n + 1) / 2) throw new IllegalStateException("bad k: " + k);
    }

    /** {number of substrings smaller than w, number of copies of w}. */
    static long[] placeOf(String s, String w) {
        String t = w + "#" + s;
        int m = w.length(), n = s.length();
        int[] z = new int[t.length()];
        for (int i = 1, l = 0, r = 0; i < t.length(); i++) {
            if (i < r) z[i] = Math.min(r - i, z[i - l]);
            while (i + z[i] < t.length() && t.charAt(z[i]) == t.charAt(i + z[i])) z[i]++;
            if (i + z[i] > r) {
                l = i;
                r = i + z[i];
            }
        }
        long smaller = 0, copies = 0;
        for (int i = 0; i < n; i++) {
            int same = z[m + 1 + i];
            if (same == m) {
                copies++;
                smaller += m - 1;
            } else if (i + same == n || s.charAt(i + same) < w.charAt(same)) {
                smaller += n - i;
            } else {
                smaller += same;
            }
        }
        return new long[] {smaller, copies};
    }

    static void judge(String s, long k, String w) {
        String name = s.substring(0, Math.min(30, s.length())) + " (" + s.length() + " letters), k = " + k;
        if (w.isEmpty() || w.length() > s.length()) throw new AssertionError(name + ": bad length " + w.length());
        long[] place = placeOf(s, w);
        if (k <= place[0] || k > place[0] + place[1]) {
            throw new AssertionError(name + ": got " + w.substring(0, Math.min(30, w.length())) + ", which has the places "
                + (place[0] + 1) + " to " + (place[0] + place[1]));
        }
    }

    static void check(String s, long k, boolean repeated) throws Exception {
        guard(s, k);
        if (s.length() > longest || slowIfRepeated && repeated && k > 20_000_000) return;
        judge(s, k, run(s + "\n" + k + "\n"));
        cases++;
    }

    static void check(String s, long k, String expected) throws Exception {
        guard(s, k);
        try {
            judge(s, k, expected);
        } catch (AssertionError e) {
            throw new IllegalStateException("bad expected value", e);
        }
        if (s.length() > longest) return;
        String got = run(s + "\n" + k + "\n");
        if (!got.equals(expected)) throw new AssertionError(s + ", k = " + k + ": expected " + expected + " but got " + got);
        cases++;
    }

    static void every(String s) throws Exception {
        String[] sorted = new String[s.length() * (s.length() + 1) / 2];
        int size = 0;
        for (int i = 0; i < s.length(); i++) for (int j = i + 1; j <= s.length(); j++) sorted[size++] = s.substring(i, j);
        Arrays.sort(sorted);
        for (int k = 1; k <= size; k++) check(s, k, sorted[k - 1]);
    }

    static void some(String s, Random random, boolean repeated) throws Exception {
        long all = (long) s.length() * (s.length() + 1) / 2;
        check(s, 1, repeated);
        check(s, all, repeated);
        check(s, 1 + (long) (random.nextDouble() * all), repeated);
        check(s, 1 + (long) (random.nextDouble() * Math.min(all, 20_000_000)), repeated);
    }

    static void refuse(String s, long k, String expected) throws Exception {
        try {
            check(s, k, expected);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("writeAll")) longest = 300;
            if (m.getName().equals("keep")) slowIfRepeated = true;
        }
        refuse("", 1, "");
        refuse("aBa", 1, "a");
        refuse("abaab", 0, "a");
        refuse("abaab", 16, "baab");
        refuse("abaab", 3, "aa");

        // Examples, dry runs, edge cases and the stored official tests
        check("baabaa", 10, "ab");
        check("abaab", 9, "abaa");
        check("abaab", 1, "a");
        check("abaab", 3, "a");
        check("abaab", 4, "aa");
        check("abaab", 10, "abaab");
        check("abaab", 13, "ba");
        check("abaab", 15, "baab");
        check("z", 1, "z");
        check("aaaa", 4, "a");
        check("aaaa", 5, "aa");
        check("aaaa", 10, "aaaa");
        check("cba", 6, "cba");
        check("abaabbaabbab", 10, "aab");
        check("sdmgaasdgiakfatiskwlpswatsgdmuew", 42, "akfatiskwlp");

        for (int length = 1; length <= 7; length++) for (String s : all(2, length)) every(s);
        for (int length = 1; length <= 5; length++) for (String s : all(3, length)) every(s);
        Random random = new Random(2109);
        for (int round = 0; round < 300; round++) some(random(random, 1 + random.nextInt(300), 1 + random.nextInt(5)), random, false);

        int n = 100_000;
        some(random(random, n, 26), random, false);
        some(random(random, n, 2), random, false);
        some("a".repeat(n), random, true);
        some("ab".repeat(n / 2), random, true);
        some("a".repeat(n - 1) + "b", random, true);
        check("a".repeat(n - 1) + "b", 5_000_000_000L, true);   // a product of two ints overflows here
        some("b" + "a".repeat(n - 1), random, true);
        some(fibonacci(n), random, true);
        some("abcdefghijklmnopqrstuvwxyz".repeat(n / 26), random, true);
        System.out.println("PASS " + cases + " cases");
    }
}
