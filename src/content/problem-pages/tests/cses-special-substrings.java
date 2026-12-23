import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Special Substrings page (run by `npm run problems:verify`).
 * Short strings are compared with a count over all substrings. Longer ones are compared with a reference that
 * sorts the prefixes by the differences between their letter counts and counts equal neighbours; it uses no hashing.
 * Slow rungs: the programs with the method "checkCounters" or "checkLargest" only get strings of at most
 * 3,000 letters, because they look at every substring. All others get every input, also n = 200,000.
 */
class Tests {
    static int cases = 0;
    static long mostSteps = Long.MAX_VALUE;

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

    static String brief(String s) {
        return s.length() <= 60 ? s : s.substring(0, 30) + "... (" + s.length() + " letters)";
    }

    static boolean letters(String s, int most) {
        if (s.length() < 1 || s.length() > most) return false;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < 'a' || s.charAt(i) > 'z') return false;
        return true;
    }

    static String random(Random random, int n, int alphabet) {
        char[] s = new char[n];
        for (int i = 0; i < n; i++) s[i] = (char) ('a' + random.nextInt(alphabet));
        return new String(s);
    }

    /** a, ab, aba, abaab, abaababa, ...: the first n letters. */
    static String fibonacci(int n) {
        StringBuilder now = new StringBuilder("ab");
        int before = 1;
        while (now.length() < n) {
            int length = now.length();
            now.append(now, 0, before);
            before = length;
        }
        return now.substring(0, n);
    }

    /** The number-th string of this length over the first letters of the alphabet. */
    static String word(int number, int length, int alphabet) {
        char[] s = new char[length];
        for (int i = 0; i < length; i++, number /= alphabet) s[i] = (char) ('a' + number % alphabet);
        return new String(s);
    }

    static long plain(String s) {
        long special = 0;
        for (int a = 0; a < s.length(); a++) {
            for (int b = a + 1; b <= s.length(); b++) {
                String piece = s.substring(a, b);
                long different = s.chars().distinct().mapToLong(c -> piece.chars().filter(d -> d == c).count()).distinct().count();
                if (different == 1) special++;
            }
        }
        return special;
    }

    static long bySorting(String s) {
        int n = s.length();
        int[] kinds = s.chars().distinct().toArray();
        int[][] row = new int[n + 1][kinds.length - 1];     // count of a kind minus count of the next kind
        int[] difference = new int[kinds.length - 1];
        for (int i = 1; i <= n; i++) {
            for (int c = 0; c < kinds.length; c++) {
                if (s.charAt(i - 1) != kinds[c]) continue;
                if (c < difference.length) difference[c]++;
                if (c > 0) difference[c - 1]--;
            }
            row[i] = difference.clone();
        }
        Arrays.sort(row, Arrays::compare);
        long special = 0, equal = 0;
        for (int i = 1; i <= n; i++) {
            equal = Arrays.equals(row[i], row[i - 1]) ? equal + 1 : 0;
            special += equal;
        }
        return special;
    }

    static void check(String s) throws Exception {
        check(s, -1);
    }

    /** expected = -1: not known in advance. */
    static void check(String s, long expected) throws Exception {
        if (!letters(s, 200_000)) throw new IllegalStateException("bad input");
        long want = bySorting(s);
        if (s.length() <= 40 && want != plain(s)) throw new IllegalStateException("the reference is wrong for " + s);
        if (expected >= 0 && expected != want) throw new IllegalStateException("bad expected value " + expected + ", not " + want);
        if (s.length() > mostSteps) return;
        String got = run(s + "\n").trim();
        if (!got.equals("" + want)) throw new AssertionError("expected " + want + " but got " + got + " for " + brief(s));
        cases++;
    }

    static void refuse(String s) throws Exception {
        try {
            check(s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("checkCounters") || m.getName().equals("checkLargest")) mostSteps = 3_000;
        }
        refuse("");
        refuse("aB");
        refuse("a b");
        refuse("a".repeat(200_001));

        // Examples, dry runs, official tests and edge cases of the page
        check("abccabab", 5);
        check("aabb", 2);
        check("a", 1);
        check("adadad", 9);
        check("aaaa", 10);
        check("abc", 1);
        check("aab", 1);
        check("aaab", 1);
        check("abaaac", 0);
        check("xzxz", 4);
        check("abcdefghijklmnopqrstuvwxyz", 1);
        check("abcdefghijklmnopqrstuvwxyza", 2);
        check("a".repeat(12) + "b".repeat(32) + "c".repeat(11));
        // Every string over a, b with up to 9 letters and over a, b, c with up to 7
        for (int length = 1; length <= 9; length++) {
            for (int i = 0; i < 1 << length; i++) check(word(i, length, 2));
        }
        for (int length = 1, all = 3; length <= 7; length++, all *= 3) {
            for (int i = 0; i < all; i++) check(word(i, length, 3));
        }
        Random random = new Random(2186);
        for (int round = 0; round < 1500; round++) check(random(random, 1 + random.nextInt(60), 1 + random.nextInt(4)));
        for (int length : new int[] {500, 3000}) for (int k = 1; k <= 26; k += 5) check(random(random, length, k));

        // Largest inputs: one letter (the largest answer), few letters, all letters in turn, long blocks
        int n = 200_000;
        check("a".repeat(n), 20_000_100_000L);
        check("ab".repeat(n / 2), 10_000_000_000L);
        check("a".repeat(n / 2) + "b".repeat(n / 2), n / 2);
        check("abcdefghijklmnopqrstuvwxyz".repeat(n / 26));
        for (int k : new int[] {2, 3, 26}) check(random(random, n, k));
        System.out.println("PASS " + cases + " cases");
    }
}
