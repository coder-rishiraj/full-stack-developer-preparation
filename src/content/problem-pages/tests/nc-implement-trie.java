import java.lang.reflect.Method;
import java.util.Random;
import java.util.TreeSet;

/**
 * Tests for every "class Trie" on the Implement Trie page (run by `npm run problems:verify`).
 * Every call is checked against an independent reference: a sorted set. The first stored word that is
 * not smaller than a prefix starts with it if any stored word does.
 * Slow rungs: the lists and the set scan get the full 3*10^4 calls, because their comparisons end at
 * the first different letter. The set of all prefixes (method "addPrefixes") copies about 2 million
 * characters for one word of 2000 letters, so it gets 10 such words and the others get 200.
 */
class Tests {
    static final int MAX_CALLS = 30_000;
    static int cases = 0;

    /** One Trie under test, driven in lockstep with the reference. */
    static final class Run {
        final String label;
        final Trie trie = new Trie();
        final TreeSet<String> reference = new TreeSet<>();
        int calls = 0;

        Run(String label) {
            this.label = label;
        }

        /** Guard: only what the statement allows. */
        void allowed(String text) {
            if (++calls > MAX_CALLS) throw new IllegalStateException(label + ": bad test case, more than 3*10^4 calls");
            if (text.isEmpty() || text.length() > 2000) throw new IllegalStateException(label + ": bad test case, length " + text.length());
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) < 'a' || text.charAt(i) > 'z') throw new IllegalStateException(label + ": bad test case, letter " + text.charAt(i));
            }
        }

        Run insert(String word) {
            allowed(word);
            trie.insert(word);
            reference.add(word);
            return this;
        }

        Run search(String word) {
            allowed(word);
            same("search", word, reference.contains(word), trie.search(word));
            return this;
        }

        Run startsWith(String prefix) {
            allowed(prefix);
            String first = reference.ceiling(prefix);
            same("startsWith", prefix, first != null && first.startsWith(prefix), trie.startsWith(prefix));
            return this;
        }

        /** For answers that are printed on the page: the page itself is checked too. */
        Run search(String word, boolean onPage) {
            if (reference.contains(word) != onPage) throw new IllegalStateException(label + ": the page is wrong about search " + word);
            return search(word);
        }

        Run startsWith(String prefix, boolean onPage) {
            boolean want = reference.stream().anyMatch(w -> w.startsWith(prefix));
            if (want != onPage) throw new IllegalStateException(label + ": the page is wrong about startsWith " + prefix);
            return startsWith(prefix);
        }

        void same(String call, String text, boolean want, boolean got) {
            if (want != got) {
                String shown = text.length() > 40 ? text.substring(0, 40) + "..." : text;
                throw new AssertionError(label + ": " + call + "(" + shown + ") expected " + want + " but got " + got);
            }
        }

        void done() {
            cases++;
        }
    }

    static void refuse(String text) {
        try {
            new Run("guard").insert(text);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid word was accepted");
    }

    static String word(Random random, int length, int letters) {
        char[] w = new char[length];
        for (int i = 0; i < length; i++) w[i] = (char) ('a' + random.nextInt(letters));
        return new String(w);
    }

    static boolean has(String method) {
        for (Method m : Trie.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    public static void main(String[] args) {
        refuse("");
        refuse("App");
        refuse("a b");
        refuse("a".repeat(2001));

        // Example 1, and the dry run (the same calls, then two more)
        new Run("example").insert("apple").search("apple", true).search("app", false).startsWith("app", true)
                .insert("app").search("app", true).done();
        new Run("dry run").insert("apple").search("apple", true).search("app", false).startsWith("app", true)
                .insert("app").search("app", true).insert("ape").startsWith("apt", false).search("ape", true).done();

        // Edge cases from sections 3 and 7
        new Run("nothing inserted").search("a", false).startsWith("a", false).done();
        new Run("prefix is the whole word").insert("sun").startsWith("sun", true).done();
        new Run("longer than every word").insert("sun").search("sunny", false).startsWith("sunny", false).done();
        new Run("same word twice").insert("sun").insert("sun").search("sun", true).search("su", false).done();
        new Run("short word after long word").insert("sunny").insert("sun").search("sun", true).search("sunny", true).search("sunn", false).done();
        new Run("first and last letter").insert("az").insert("za").search("az", true).search("za", true).search("zz", false).startsWith("z", true).done();

        // The longest words: a's only, and random letters
        String longest = "a".repeat(2000);
        new Run("2000 letters").insert(longest).search(longest).search(longest.substring(1)).startsWith(longest.substring(1))
                .startsWith(longest.substring(1) + "b").done();
        Random random = new Random(27);
        Run big = new Run("many long words");
        int count = has("addPrefixes") ? 10 : 200;
        for (int i = 0; i < count; i++) {
            String w = word(random, 2000, 26);
            big.insert(w).search(w).startsWith(w.substring(0, 1999)).search(w.substring(0, 1999));
        }
        big.done();

        // The full number of calls: half inserts, half queries that find nothing
        Run full = new Run("3*10^4 calls");
        for (int i = 0; i < 15_000; i++) full.insert(word(random, 10, 26));
        for (int i = 0; i < 7_500; i++) full.search(word(random, 10, 26)).startsWith("q" + word(random, 7, 26));
        full.done();

        // Short random runs with few letters, so that words are often prefixes of each other
        for (int t = 0; t < 3000; t++) {
            Run run = new Run("random run " + t);
            int letters = 1 + random.nextInt(3);
            for (int calls = 1 + random.nextInt(60); calls > 0; calls--) {
                String w = word(random, 1 + random.nextInt(6), letters);
                int op = random.nextInt(3);
                if (op == 0) run.insert(w);
                else if (op == 1) run.search(w);
                else run.startsWith(w);
            }
            run.done();
        }
        System.out.println("PASS " + cases + " cases");
    }
}
