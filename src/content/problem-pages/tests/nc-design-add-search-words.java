import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Tests for every "class WordDictionary" on the Design Add/Search Words page (run by `npm run problems:verify`).
 * Every search is checked against an independent reference: the pattern is used as a regular expression
 * (a dot means "any character" there too) and tried on every added word.
 * Slow rungs: the two scans compare every word with the pattern, up to 5000 * 5000 pairs at the full
 * size. The full-size case uses 5000 words and 5000 searches whose answers are known by construction,
 * so the reference does not have to run there. All rungs finish it.
 */
class Tests {
    static final int MAX_CALLS = 10_000;
    static int cases = 0;

    static final class Run {
        final String label;
        final WordDictionary dictionary = new WordDictionary();
        final Set<String> reference = new HashSet<>();
        int calls = 0;

        Run(String label) {
            this.label = label;
        }

        /** Guard: only what the statement allows. */
        void allowed(String text, String shape) {
            if (++calls > MAX_CALLS) throw new IllegalStateException(label + ": bad test case, more than 10^4 calls");
            if (!text.matches(shape)) throw new IllegalStateException(label + ": bad test case, " + text);
            if (text.chars().filter(ch -> ch == '.').count() > 2) throw new IllegalStateException(label + ": bad test case, more than 2 dots");
        }

        Run add(String word) {
            allowed(word, "[a-z]{1,25}");
            dictionary.addWord(word);
            reference.add(word);
            return this;
        }

        boolean expected(String pattern) {
            Pattern regex = Pattern.compile(pattern);
            return reference.stream().anyMatch(w -> regex.matcher(w).matches());
        }

        Run search(String pattern) {
            return known(pattern, expected(pattern));
        }

        /** An answer printed on the page: the page itself is checked too. */
        Run search(String pattern, boolean onPage) {
            if (expected(pattern) != onPage) throw new IllegalStateException(label + ": the page is wrong about " + pattern);
            return known(pattern, onPage);
        }

        Run known(String pattern, boolean want) {
            allowed(pattern, "[a-z.]{1,25}");
            boolean got = dictionary.search(pattern);
            if (got != want) throw new AssertionError(label + ": search(" + pattern + ") expected " + want + " but got " + got);
            return this;
        }

        void done() {
            cases++;
        }
    }

    static void refuse(Runnable bad) {
        try {
            bad.run();
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** The number i written with a fixed count of letters, 'a' = 0. */
    static String code(int i, int length) {
        char[] w = new char[length];
        for (int p = length - 1; p >= 0; p--) {
            w[p] = (char) ('a' + i % 26);
            i /= 26;
        }
        return new String(w);
    }

    public static void main(String[] args) {
        refuse(() -> new Run("guard").add(""));
        refuse(() -> new Run("guard").add("b.d"));
        refuse(() -> new Run("guard").add("a".repeat(26)));
        refuse(() -> new Run("guard").search("..."));
        refuse(() -> new Run("guard").search("A."));

        // The official example, and the dry run
        new Run("example").add("bad").add("dad").add("mad").search("pad", false).search("bad", true)
                .search(".ad", true).search("b..", true).done();
        new Run("dry run").add("bad").add("dad").add("day").search(".ay", true).search("da", false).search("..x", false)
                .search("b.d", true).done();

        // Edge cases from sections 3 and 7
        new Run("nothing added").search("a", false).search(".", false).done();
        new Run("only dots").add("a").search(".", true).search("..", false).add("ab").search("..", true).done();
        new Run("shorter than a word").add("bad").search("ba", false).search("b.", false).search(".a", false).done();
        new Run("longer than every word").add("bad").search("bad.", false).search("badd", false).done();
        new Run("same word twice").add("bad").add("bad").search("ba.", true).search("bad", true).done();
        new Run("word and its beginning").add("bad").add("ba").search("b.", true).search("b..", true).done();
        new Run("dots at both ends").add("xyz").search(".y.", true).search(".x.", false).done();
        new Run("first and last letter").add("az").search("a.", true).search(".z", true).search(".a", false).done();
        String longest = "abcdefghijklmnopqrstuvwxy";
        new Run("25 letters").add(longest).search("." + longest.substring(1, 24) + ".", true)
                .search("." + longest.substring(1, 24) + "z", false).search(longest.substring(1), false).done();

        // Full size, slow for the scans: 5000 words that differ only at the end, and searches that fail late
        Run same = new Run("5000 words with the same start");
        String start = "a".repeat(19);
        for (int i = 0; i < 5000; i++) same.add("aa" + start + code(i, 3) + "a");
        for (int i = 0; i < 5000; i++) same.known(".." + start + code(i, 3) + "b", false);
        same.done();
        // Full size, slow for the trie and for filling in letters: both dots in front, then a common middle
        Run wide = new Run("dots in front");
        for (int i = 0; i < 5000; i++) wide.add(code(i % 676, 2) + "m".repeat(20) + code(i / 676, 3));
        for (int i = 0; i < 5000; i++) wide.known(".." + "m".repeat(20) + "zz" + (char) ('a' + i % 26), false);
        wide.done();

        Random random = new Random(265);
        for (int t = 0; t < 3000; t++) {
            Run run = new Run("random run " + t);
            int letters = 1 + random.nextInt(4);
            for (int calls = 1 + random.nextInt(40); calls > 0; calls--) {
                char[] w = new char[1 + random.nextInt(5)];
                for (int i = 0; i < w.length; i++) w[i] = (char) ('a' + random.nextInt(letters));
                if (random.nextInt(3) == 0) {
                    run.add(new String(w));
                } else {
                    for (int dots = random.nextInt(3); dots > 0; dots--) w[random.nextInt(w.length)] = '.';
                    run.search(new String(w));
                }
            }
            run.done();
        }
        System.out.println("PASS " + cases + " cases");
    }
}
