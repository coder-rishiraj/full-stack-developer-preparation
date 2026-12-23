import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Alien Dictionary page (run by `npm run problems:verify`).
 * Any valid order is accepted: it must hold every letter of the words once, and the list must be
 * sorted by it. Whether an order exists is decided independently: rules from every pair of words
 * (not only neighbours), a transitive closure, and a check that no letter comes before itself.
 * Slow rung: the search over all orders (method "search") gets lists with at most 7 letters.
 */
class Tests {
    static int cases = 0;
    static boolean allOrders;

    static void validate(String[] words) {
        if (words.length < 1 || words.length > 100) throw new IllegalStateException("bad number of words");
        for (String w : words) if (!w.matches("[a-z]{1,100}")) throw new IllegalStateException("bad word: " + w);
    }

    static boolean[] letters(String[] words) {
        boolean[] in = new boolean[26];
        for (String w : words) for (char c : w.toCharArray()) in[c - 'a'] = true;
        return in;
    }

    static boolean possible(String[] words) {
        boolean[][] r = new boolean[26][26];
        for (int i = 0; i < words.length; i++) {
            for (int j = i + 1; j < words.length; j++) {
                String a = words[i], b = words[j];
                if (a.equals(b)) continue;
                if (a.startsWith(b)) return false;
                if (b.startsWith(a)) continue;
                int p = 0;
                while (a.charAt(p) == b.charAt(p)) p++;
                r[a.charAt(p) - 'a'][b.charAt(p) - 'a'] = true;
            }
        }
        for (int k = 0; k < 26; k++) {
            for (int i = 0; i < 26; i++) {
                for (int j = 0; j < 26; j++) if (r[i][k] && r[k][j]) r[i][j] = true;
            }
        }
        for (int i = 0; i < 26; i++) if (r[i][i]) return false;
        return true;
    }

    /** Null if the order is a right answer, otherwise what is wrong with it. */
    static String problem(String[] words, String order) {
        if (!possible(words)) return order.isEmpty() ? null : "no order exists, the answer must be empty";
        boolean[] in = letters(words);
        int count = 0;
        for (boolean b : in) if (b) count++;
        if (order.length() != count) return "the words have " + count + " different letters";
        int[] rank = new int[26];
        Arrays.fill(rank, -1);
        for (int i = 0; i < count; i++) {
            char c = order.charAt(i);
            if (c < 'a' || c > 'z' || !in[c - 'a'] || rank[c - 'a'] >= 0) return "wrong letter " + c;
            rank[c - 'a'] = i;
        }
        for (int i = 0; i + 1 < words.length; i++) {
            StringBuilder a = new StringBuilder(), b = new StringBuilder();
            for (char c : words[i].toCharArray()) a.append((char) ('a' + rank[c - 'a']));
            for (char c : words[i + 1].toCharArray()) b.append((char) ('a' + rank[c - 'a']));
            if (a.toString().compareTo(b.toString()) > 0) return words[i] + " must not stand before " + words[i + 1];
        }
        return null;
    }

    static void check(boolean want, String... words) {
        validate(words);
        if (possible(words) != want) throw new IllegalStateException("the test is wrong: " + Arrays.toString(words));
        int count = 0;
        for (boolean b : letters(words)) if (b) count++;
        if (allOrders && count > 7) return;
        String[] copy = words.clone();
        String got = new Solution().foreignDictionary(words);
        String input = Arrays.toString(words);
        if (input.length() > 300) input = input.substring(0, 300) + "...";
        String wrong = problem(words, got);
        if (wrong != null) throw new AssertionError(input + " gave \"" + got + "\": " + wrong);
        if (!Arrays.equals(copy, words)) throw new AssertionError(input + ": the input was changed");
        cases++;
    }

    static void refuse(String... words) {
        try {
            check(true, words);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** Random words over the first letters of a hidden alphabet, sorted by that alphabet. */
    static String[] sortedWords(int count, int length, int letters, Random random) {
        String[] words = new String[count];
        for (int i = 0; i < count; i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = 1 + random.nextInt(length); j > 0; j--) sb.append((char) ('a' + random.nextInt(letters)));
            words[i] = sb.toString();
        }
        Arrays.sort(words);
        int[] name = new int[26];
        for (int i = 0; i < 26; i++) name[i] = i;
        for (int i = 25; i > 0; i--) {
            int j = random.nextInt(i + 1), t = name[i];
            name[i] = name[j];
            name[j] = t;
        }
        for (int i = 0; i < count; i++) {
            StringBuilder sb = new StringBuilder();
            for (char c : words[i].toCharArray()) sb.append((char) ('a' + name[c - 'a']));
            words[i] = sb.toString();
        }
        return words;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("search")) allOrders = true;
        refuse();
        refuse("ab", "");
        refuse("aB");
        refuse("a".repeat(101));
        if (problem(new String[] {"z", "o"}, "oz") == null) throw new IllegalStateException("the checker is too kind");
        if (problem(new String[] {"z", "o"}, "z") == null) throw new IllegalStateException("the checker is too kind");
        if (problem(new String[] {"abc", "ab"}, "abc") == null) throw new IllegalStateException("the checker is too kind");

        // Examples, dry runs and edge cases on the page
        check(true, "z", "o");
        check(true, "hrn", "hrf", "er", "enn", "rfnn");
        check(false, "abc", "ab");
        check(true, "ab", "abc");
        check(false, "z", "x", "z");
        check(true, "abc");
        check(true, "z", "z");
        check(true, "ac", "ad", "bc", "bd");
        check(false, "a", "b", "ca", "cb", "da", "cc");
        check(true, "ab", "ac", "b");
        check(true, "wrt", "wrf", "er", "ett", "rftt");

        Random random = new Random(35);
        for (int t = 0; t < 1500; t++) {
            int letters = 1 + random.nextInt(6);
            String[] words = sortedWords(1 + random.nextInt(8), 4, letters, random);
            check(true, words);
            if (words.length > 1) {                      // swap two words: often no order is left
                int i = random.nextInt(words.length), j = random.nextInt(words.length);
                String s = words[i];
                words[i] = words[j];
                words[j] = s;
                check(possible(words), words);
            }
        }
        // Largest inputs: 100 words of up to 100 letters
        for (int t = 0; t < 50; t++) check(true, sortedWords(100, 100, 26, random));
        String[] equalStart = new String[100];
        for (int i = 0; i < 100; i++) equalStart[i] = "a".repeat(99) + (char) ('b' + i / 4);
        check(true, equalStart);
        String[] prefixes = new String[100];
        for (int i = 0; i < 100; i++) prefixes[i] = "a".repeat(i + 1);
        check(true, prefixes);
        prefixes[99] = "a";
        check(false, prefixes);
        System.out.println("PASS " + cases + " cases");
    }
}
