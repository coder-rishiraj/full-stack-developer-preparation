import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "public class Main" on the CSES Edit Distance page (run by `npm run problems:verify`).
 * Short words are compared with a breadth-first search that really changes the word, one operation at a time.
 * Longer ones are compared with "the furthest place on each diagonal after d operations", which shares no
 * table with the page. Its result is checked against the search on the short words.
 * Slow rungs: the plain recursion (method "edits") only gets n + m up to 16. The recursion with a table
 * (method "remember") only gets n + m up to 3000, because of the depth of its calls.
 */
class Tests {
    static int cases = 0;
    static int maxSum = 10_000;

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

    /** Breadth-first search over words with the letters A to C and at most `longest` letters. */
    static int search(String s, String t, int longest) {
        Map<String, Integer> steps = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        steps.put(s, 0);
        queue.add(s);
        while (!steps.containsKey(t)) {
            String word = queue.remove();
            for (int p = 0; p <= word.length(); p++) {
                String left = word.substring(0, p), right = word.substring(p);
                for (char c = 'A'; c <= 'C'; c++) {
                    if (word.length() < longest) visit(left + c + right, word, steps, queue);
                    if (!right.isEmpty()) visit(left + c + right.substring(1), word, steps, queue);
                }
                if (!right.isEmpty()) visit(left + right.substring(1), word, steps, queue);
            }
        }
        return steps.get(t);
    }

    static void visit(String next, String word, Map<String, Integer> steps, ArrayDeque<String> queue) {
        if (steps.putIfAbsent(next, steps.get(word) + 1) == null) queue.add(next);
    }

    /** reach[k] = the largest j that d operations can reach with j - i = k. */
    static int byDiagonals(String s, String t) {
        int n = s.length(), m = t.length(), shift = n + 1;
        int[] reach = new int[n + m + 3];
        java.util.Arrays.fill(reach, -9);
        for (int d = 0; ; d++) {
            int[] next = new int[n + m + 3];
            java.util.Arrays.fill(next, -9);
            for (int k = Math.max(-n, -d); k <= Math.min(m, d); k++) {
                int j = d == 0 ? 0 : Math.max(reach[k + shift] + 1, Math.max(reach[k + shift - 1] + 1, reach[k + shift + 1]));
                j = Math.min(j, Math.min(m, n + k));
                if (j < 0 || j < k) continue;
                while (j < m && j - k < n && s.charAt(j - k) == t.charAt(j)) j++;
                next[k + shift] = j;
            }
            if (next[m - n + shift] == m) return d;
            reach = next;
        }
    }

    static void check(String s, String t) throws Exception {
        if (!s.matches("[A-Z]{1,5000}") || !t.matches("[A-Z]{1,5000}")) throw new IllegalStateException("invalid case");
        if (s.length() + t.length() > maxSum) return;
        int want = byDiagonals(s, t);
        String got = run(s + "\n" + t + "\n").trim();
        if (!got.equals("" + want)) {
            String shown = s.length() + t.length() > 60 ? "lengths " + s.length() + " and " + t.length() : s + " " + t;
            throw new AssertionError(shown + ": expected " + want + " but got " + got);
        }
        cases++;
    }

    static void expect(int want, String s, String t) throws Exception {
        if (byDiagonals(s, t) != want) throw new IllegalStateException("bad expected value " + want + " for " + s + " " + t);
        check(s, t);
    }

    static void refuse(String s, String t) throws Exception {
        try {
            check(s, t);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static String word(Random random, int length, int letters) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) sb.append((char) ('A' + random.nextInt(letters)));
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("edits")) maxSum = 16;
            if (m.getName().equals("remember")) maxSum = 3000;
        }
        refuse("", "A");
        refuse("A", "");
        refuse("a", "A");
        refuse("A B", "A");
        refuse("A".repeat(5001), "A");

        expect(2, "LOVE", "MOVIE");                         // the CSES example
        expect(2, "ABCD", "BCDA");                          // Example 2
        expect(2, "AB", "BC");                              // the dry runs of the recursion
        expect(0, "A", "A");
        expect(1, "A", "B");
        expect(0, "MOVIE", "MOVIE");
        expect(6, "L", "LLLLLLL");
        expect(6, "L", "LOLOLOL");
        expect(2, "LOL", "L");
        expect(5, "AAAAA", "BBBBB");
        expect(2, "AB", "BA");                              // a swap costs two operations
        expect(4, "KITTENS", "SITTING".substring(0, 5));

        Random random = new Random(1639);
        for (int t = 0; t < 150; t++) {
            String a = word(random, 1 + random.nextInt(5), 3), b = word(random, 1 + random.nextInt(5), 3);
            if (search(a, b, 6) != byDiagonals(a, b)) throw new IllegalStateException("the references disagree");
            check(a, b);
        }
        for (int t = 0; t < 200; t++) {
            int letters = 1 + random.nextInt(5);
            check(word(random, 1 + random.nextInt(8), letters), word(random, 1 + random.nextInt(8), letters));
        }
        for (int t = 0; t < 60; t++) {
            int letters = 1 + random.nextInt(26);
            check(word(random, 1 + random.nextInt(200), letters), word(random, 1 + random.nextInt(200), letters));
        }
        String big = word(random, 5000, 26);
        expect(0, big, big);
        expect(5000, "A".repeat(5000), "B".repeat(5000));
        expect(4999, "A", "A".repeat(5000));
        expect(4999, "A".repeat(5000), "A");
        expect(1500, "A".repeat(1500), "B".repeat(1500));
        expect(2, big, big.substring(1) + "A");
        check(big, word(random, 5000, 26));
        System.out.println("PASS " + cases + " cases");
    }
}
