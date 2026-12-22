import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the Word Combinations page (run by `npm run problems:verify`).
 * Expected answers for small texts come from an independent brute force: every way to cut the text into
 * pieces (2^(n-1) of them), counted if all pieces are words. Large cases have an answer that is known
 * from a formula or from a short recurrence written down here.
 * Slow rungs are recognised by a method name and skip the inputs they cannot finish:
 *   countWays (all splits): texts up to 14 letters, and longer ones only if they have a dead end early;
 *   compareEveryWord: n * k up to 5*10^7, and n * (total length of the words) up to 3*10^8;
 *   cutAndLookUp: n * (sum of the different word lengths) up to 3*10^8.
 */
class Tests {
    static final long MOD = 1_000_000_007;
    static int cases = 0;
    static boolean allSplits, everyWord, cuts;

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

    static long brute(String text, Set<String> words) {
        int n = text.length();
        long count = 0;
        for (int mask = 0; mask < 1 << (n - 1); mask++) {       // bit p set: cut after letter p
            boolean ok = true;
            int from = 0;
            for (int p = 0; p < n && ok; p++) {
                if (p == n - 1 || (mask >> p & 1) == 1) {
                    ok = words.contains(text.substring(from, p + 1));
                    from = p + 1;
                }
            }
            if (ok) count++;
        }
        return count % MOD;
    }

    static void validate(String text, List<String> words) {
        if (!text.matches("[a-z]{1,5000}")) throw new IllegalStateException("bad test case: text");
        if (words.isEmpty() || words.size() > 100_000) throw new IllegalStateException("bad test case: k = " + words.size());
        long total = 0;
        for (String w : words) {
            if (w.isEmpty() || !w.chars().allMatch(ch -> ch >= 'a' && ch <= 'z')) throw new IllegalStateException("bad test case: word");
            total += w.length();
        }
        if (total > 1_000_000) throw new IllegalStateException("bad test case: total length " + total);
        if (new HashSet<>(words).size() != words.size()) throw new IllegalStateException("bad test case: a word twice");
    }

    static void check(String label, String text, List<String> words, long want) throws Exception {
        validate(text, words);
        if (allSplits && (text.length() > 14 || words.size() > 1000)) return;
        if (everyWord) {
            long total = words.stream().mapToLong(String::length).sum();
            if ((long) text.length() * words.size() > 50_000_000 || total * text.length() > 300_000_000) return;
        }
        if (cuts) {
            long sum = words.stream().mapToInt(String::length).filter(x -> x <= text.length()).distinct().asLongStream().sum();
            if (sum * text.length() > 300_000_000) return;
        }
        String got = run(text + "\n" + words.size() + "\n" + String.join("\n", words) + "\n").trim();
        if (!got.equals(Long.toString(want))) throw new AssertionError(label + ": expected " + want + " but got " + got);
        cases++;
    }

    static void small(long onPage, String text, String... words) throws Exception {
        if (brute(text, Set.of(words)) != onPage) throw new IllegalStateException("the page is wrong about " + text);
        check(text, text, List.of(words), onPage);
    }

    static void refuse(String text, List<String> words) {
        try {
            validate(text, words);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("countWays")) allSplits = true;
            if (m.getName().equals("compareEveryWord")) everyWord = true;
            if (m.getName().equals("cutAndLookUp")) cuts = true;
        }
        refuse("", List.of("a"));
        refuse("a", List.of());
        refuse("a", List.of("a", "a"));
        refuse("aB", List.of("a"));
        refuse("a", List.of("a".repeat(1_000_001)));
        refuse("a".repeat(5001), List.of("a"));

        // The example (also the dry run), the edge cases of section 3 and the mistakes of section 11
        small(2, "ababc", "ab", "abab", "c", "cb");
        small(1, "a", "a");
        small(0, "a", "b");
        small(0, "ab", "abc");
        small(1, "abc", "abc");
        small(0, "aab", "a");
        small(0, "baa", "a");
        small(4, "aaaa", "a", "aaa", "aaaa");
        small(8, "aaaa", "a", "aa", "aaa", "aaaa");
        small(1, "zz", "z");
        small(1, "abcd", "ab", "cd", "abc");
        small(3, "aaa", "a", "aa");

        // All a's: words a and aa give Fibonacci numbers, far above the modulus
        String longText = "a".repeat(5000);
        long before = 1, now = 1;
        for (int i = 2; i <= 5000; i++) {
            long next = (before + now) % MOD;
            before = now;
            now = next;
        }
        check("fibonacci", longText, List.of("a", "aa"), now);
        // Words a, aa, ..., 1413 letters: total 998991. Longest walks from every position
        List<String> steps = new ArrayList<>();
        for (int len = 1; len <= 1413; len++) steps.add("a".repeat(len));
        long[] ways = new long[5001];
        ways[0] = 1;
        long window = 0;
        for (int i = 1; i <= 5000; i++) {
            window = (window + ways[i - 1] + (i - 1 >= 1413 ? MOD - ways[i - 1 - 1413] : 0)) % MOD;
            ways[i] = window;
        }
        check("1413 lengths", longText, steps, ways[5000]);
        // One word with 10^6 letters, longer than the text; and one with 10^6 - 1 next to "a"
        check("word longer than the text", longText, List.of("a".repeat(1_000_000)), 0);
        check("one long word and a", longText, List.of("a".repeat(999_999), "a"), 1);
        // The whole text is one word
        check("whole text", longText, List.of(longText), 1);
        // 10^5 words of up to 10 letters
        Random random = new Random(1731);
        Set<String> many = new HashSet<>();
        while (many.size() < 100_000) {
            StringBuilder w = new StringBuilder("b");
            while (w.length() < 10) w.append((char) ('a' + random.nextInt(26)));
            many.add(w.toString());
        }
        check("10^5 words, none fits", longText, new ArrayList<>(many), 0);

        for (int t = 0; t < 2500; t++) {
            int letters = 1 + random.nextInt(3);
            String text = word(random, 1 + random.nextInt(11), letters);
            Set<String> words = new HashSet<>();
            for (int k = 1 + random.nextInt(10); k > 0; k--) words.add(word(random, 1 + random.nextInt(4), letters));
            check(text + " " + words, text, new ArrayList<>(words), brute(text, words));
        }
        System.out.println("PASS " + cases + " cases");
    }

    static String word(Random random, int length, int letters) {
        StringBuilder w = new StringBuilder();
        while (w.length() < length) w.append((char) ('a' + random.nextInt(letters)));
        return w.toString();
    }
}
