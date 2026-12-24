import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Counting Reorders page (run by `npm run problems:verify`).
 * Short words: all different words are listed and checked one by one. Words with up to four letters: a table over
 * the remaining copies and the last letter. Large words: cases with a known answer (all different, one letter on
 * every second place, one letter that leaves exactly one gap free, too many copies).
 * Slow rungs: the program that builds the words (method "place") gets words with at most 9 letters, the one that
 * inserts letters (method "insert") words with at most 130. The third one gets everything, also n = 5000.
 */
class Tests {
    static final long P = 1_000_000_007;
    static int cases = 0;
    static int longest = 5000;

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

    static void check(String word, long want) throws Exception {
        if (word.isEmpty() || word.length() > 5000 || !word.matches("[a-z]+")) throw new IllegalStateException("bad word");
        if (want < 0 || want >= P) throw new IllegalStateException("bad expected value " + want);
        if (word.length() <= 7 && list(word) != want) throw new IllegalStateException("wrong expected value for " + word);
        if (word.length() > longest) return;
        String got = run(word + "\n").trim();
        if (!got.equals("" + want)) {
            throw new AssertionError((word.length() < 60 ? word : word.length() + " letters") + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void refuse(String word, long want) throws Exception {
        try {
            check(word, want);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + word);
    }

    /** All different words in alphabetical order, one after another. */
    static long list(String word) {
        char[] w = word.toCharArray();
        Arrays.sort(w);
        long good = 0;
        while (true) {
            boolean fine = true;
            for (int i = 1; i < w.length; i++) if (w[i] == w[i - 1]) fine = false;
            if (fine) good++;
            int i = w.length - 2;
            while (i >= 0 && w[i] >= w[i + 1]) i--;
            if (i < 0) return good;
            int j = w.length - 1;
            while (w[j] <= w[i]) j--;
            char t = w[i];
            w[i] = w[j];
            w[j] = t;
            Arrays.sort(w, i + 1, w.length);
        }
    }

    /** Four letters with these counts: ways[a][b][c][d][last]. */
    static long table(int[] n) {
        long[][][][][] ways = new long[n[0] + 1][n[1] + 1][n[2] + 1][n[3] + 1][5];
        ways[0][0][0][0][4] = 1;
        for (int a = 0; a <= n[0]; a++) for (int b = 0; b <= n[1]; b++) for (int c = 0; c <= n[2]; c++) {
            for (int d = 0; d <= n[3]; d++) {
                for (int last = 0; last < 5; last++) {
                    long w = ways[a][b][c][d][last] % P;
                    if (w == 0) continue;
                    if (last != 0 && a < n[0]) ways[a + 1][b][c][d][0] += w;
                    if (last != 1 && b < n[1]) ways[a][b + 1][c][d][1] += w;
                    if (last != 2 && c < n[2]) ways[a][b][c + 1][d][2] += w;
                    if (last != 3 && d < n[3]) ways[a][b][c][d + 1][3] += w;
                }
            }
        }
        long sum = 0;
        for (long w : ways[n[0]][n[1]][n[2]][n[3]]) sum += w;
        return sum % P;
    }

    static String word(int[] counts, Random random) {
        StringBuilder s = new StringBuilder();
        for (int c = 0; c < counts.length; c++) for (int i = 0; i < counts[c]; i++) s.append((char) ('a' + c));
        char[] w = s.toString().toCharArray();
        for (int i = w.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char t = w[i];
            w[i] = w[j];
            w[j] = t;
        }
        return new String(w);
    }

    static BigInteger factorial(int n) {
        BigInteger f = BigInteger.ONE;
        for (int i = 2; i <= n; i++) f = f.multiply(BigInteger.valueOf(i));
        return f;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("place")) longest = 9;
            if (m.getName().equals("insert")) longest = 130;
        }
        refuse("", 1);
        refuse("aB", 2);
        refuse("aab", 2);
        refuse("ab", P + 2);
        refuse("a".repeat(5001), 0);

        // Examples, dry runs, edge cases of the page, small official tests
        check("aabc", 6);
        check("aabb", 2);
        check("aab", 1);
        check("a", 1);
        check("z", 1);
        check("aa", 0);
        check("ab", 2);
        check("aaabb", 1);
        check("aaab", 0);
        check("aabbcc", 30);
        check("cbabcbac", 74);
        check("cddcacea", 384);

        // Every word up to length 6 over four letters, given by its counts
        Random random = new Random(2421);
        for (int a = 0; a <= 6; a++) for (int b = 0; a + b <= 6; b++) for (int c = 0; a + b + c <= 6; c++) {
            for (int d = 0; a + b + c + d <= 6; d++) {
                if (a + b + c + d == 0) continue;
                String w = word(new int[] {a, b, c, d}, random);
                check(w, list(w));
            }
        }
        // Random words with 7 to 9 letters, listed
        for (int t = 0; t < 40; t++) {
            int[] counts = new int[2 + random.nextInt(5)];
            for (int i = 7 + random.nextInt(3); i > 0; i--) counts[random.nextInt(counts.length)]++;
            String w = word(counts, random);
            check(w, list(w));
        }
        // Up to four letters with many copies
        for (int t = 0; t < 60; t++) {
            int[] counts = new int[4];
            for (int i = 0; i < 4; i++) counts[i] = random.nextInt(t < 50 ? 12 : 27);
            if (counts[0] + counts[1] + counts[2] + counts[3] == 0) continue;
            check(word(counts, random), table(counts));
        }
        // All 26 letters once
        String alphabet = "abcdefghijklmnopqrstuvwxyz";
        for (int n = 10; n <= 26; n++) check(alphabet.substring(0, n), factorial(n).mod(BigInteger.valueOf(P)).longValue());

        // Known answers for long words
        for (int half : new int[] {10, 60, 1000, 2499}) {
            check(word(new int[] {half, half}, random), 2);
            check(word(new int[] {half + 1, half}, random), 1);
            check(word(new int[] {half - 1, half + 1}, random), 0);
            int[] others = new int[26];
            for (int i = 0; i < half; i++) others[1 + random.nextInt(25)]++;
            BigInteger orders = factorial(half);
            long equalPairs = 0;
            for (int c : others) {
                orders = orders.divide(factorial(c));
                equalPairs += (long) c * (c - 1);
            }
            BigInteger p = BigInteger.valueOf(P);
            others[0] = half + 1;                       // the letters a stand on all odd places
            check(word(others, random), orders.mod(p).longValue());
            others[0] = half;                           // one gap has no a: an outer one, or one between two different letters
            BigInteger all = BigInteger.valueOf((long) half * (half - 1));
            BigInteger different = orders.multiply(all.subtract(BigInteger.valueOf(equalPairs))).divide(all);
            BigInteger want = orders.multiply(BigInteger.TWO).add(different.multiply(BigInteger.valueOf(half - 1)));
            check(word(others, random), want.mod(p).longValue());
            others[0] = half + 2;
            check(word(others, random), 0);
        }
        check("q".repeat(5000), 0);
        check(word(new int[] {2500, 2500}, random), 2);
        System.out.println("PASS " + cases + " cases");
    }
}
