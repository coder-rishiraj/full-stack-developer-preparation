import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Word Search II page (run by `npm run problems:verify`).
 * Expected answers come from an independent search without recursion and without a trie: for one word it
 * keeps all paths that spell the first i letters, as lists of cells, and extends them letter by letter.
 * The answer is compared as a set, a word twice is an error, and the board must be unchanged.
 * Slow rung: one search per word (method "exists") skips the 12 x 12 board of equal letters with 17,576
 * words that all fail at their last letters. The other rungs run it.
 */
class Tests {
    static int cases = 0;
    static boolean perWord = false;

    static boolean onBoard(char[][] board, String word) {
        int rows = board.length, cols = board[0].length;
        List<int[]> paths = new ArrayList<>();
        for (int cell = 0; cell < rows * cols; cell++) {
            if (board[cell / cols][cell % cols] == word.charAt(0)) paths.add(new int[] {cell});
        }
        for (int i = 1; i < word.length(); i++) {
            List<int[]> longer = new ArrayList<>();
            for (int[] path : paths) {
                int last = path[i - 1];
                for (int cell : new int[] {last - cols, last + cols, last - 1, last + 1}) {
                    if (cell < 0 || cell >= rows * cols || (cell / cols != last / cols && cell % cols != last % cols)) continue;
                    if (board[cell / cols][cell % cols] != word.charAt(i)) continue;
                    if (Arrays.stream(path).anyMatch(used -> used == cell)) continue;
                    int[] next = Arrays.copyOf(path, i + 1);
                    next[i] = cell;
                    longer.add(next);
                }
            }
            paths = longer;
        }
        return !paths.isEmpty();
    }

    static void validate(char[][] board, String[] words) {
        if (board.length < 1 || board.length > 12) throw new IllegalStateException("bad test case: " + board.length + " rows");
        for (char[] row : board) {
            if (row.length != board[0].length || !new String(row).matches("[a-z]{1,12}")) throw new IllegalStateException("bad test case: row " + new String(row));
        }
        if (words.length < 1 || words.length > 30_000) throw new IllegalStateException("bad test case: " + words.length + " words");
        for (String w : words) {
            if (!w.matches("[a-z]{1,10}")) throw new IllegalStateException("bad test case: word " + w);
        }
        if (new HashSet<>(Arrays.asList(words)).size() != words.length) throw new IllegalStateException("bad test case: a word twice");
    }

    static char[][] board(String... rows) {
        char[][] board = new char[rows.length][];
        for (int r = 0; r < rows.length; r++) board[r] = rows[r].toCharArray();
        return board;
    }

    static void check(String label, char[][] board, String[] words, Set<String> want) {
        validate(board, words);
        char[][] given = new char[board.length][];
        for (int r = 0; r < board.length; r++) given[r] = board[r].clone();
        List<String> got = new Solution().findWords(given, words.clone());
        Set<String> set = new HashSet<>(got);
        if (set.size() != got.size()) throw new AssertionError(label + ": a word twice in " + got);
        if (!set.equals(want)) throw new AssertionError(label + ": expected " + want.size() + " words but got " + set.size() + (want.size() < 20 ? " " + want + " / " + got : ""));
        if (!Arrays.deepEquals(given, board)) throw new AssertionError(label + ": the board was changed: " + Arrays.deepToString(given));
        cases++;
    }

    static Set<String> expected(char[][] board, String[] words) {
        Set<String> want = new HashSet<>();
        for (String w : words) if (onBoard(board, w)) want.add(w);
        return want;
    }

    /** rows and words as "a b c"; onPage are the found words, also separated by spaces. */
    static void page(String rows, String words, String onPage) {
        char[][] board = board(rows.split(" "));
        String[] list = words.split(" ");
        Set<String> want = onPage.isEmpty() ? Set.of() : Set.of(onPage.split(" "));
        if (!expected(board, list).equals(want)) throw new IllegalStateException("the page is wrong about " + rows + ": " + expected(board, list));
        check(rows + " / " + words, board, list, want);
    }

    static void refuse(char[][] board, String... words) {
        try {
            validate(board, words);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("exists")) perWord = true;
        }
        refuse(board("ab", "a"), "a");
        refuse(board("aB"), "a");
        refuse(board("a#"), "a");
        refuse(board("abcdefghijklm"), "a");
        refuse(board("ab"), "a", "a");
        refuse(board("ab"), "abcdefghijk");
        refuse(board("ab"));

        // Official examples, dry runs, edge cases and mistakes on the page
        page("oaan etae ihkr iflv", "oath pea eat rain", "oath eat");
        page("ab cd", "abcb", "");
        page("oat aeh", "oat oath eat tea", "oat oath eat");
        page("a", "a b", "a");
        page("aa", "a aa aaa", "a aa");
        page("aba", "ab ba aba", "ab ba aba");
        page("ab cd", "ad bc abdc", "abdc");
        page("abc", "abc cba bca", "abc cba");
        page("a b c", "abc cba ac", "abc cba");
        page("oat", "oat oats", "oat");
        page("aab caa bca", "aaca", "aaca");
        page("oa th", "oath oat tho", "");
        page("oa ht", "oath oat tho", "oath oat tho");

        // 12 x 12, all equal letters
        String[] rows = new String[12];
        Arrays.fill(rows, "a".repeat(12));
        char[][] same = board(rows);
        String[] lengths = new String[10];
        for (int i = 0; i < 10; i++) lengths[i] = "a".repeat(i + 1);
        check("a's only", same, lengths, new HashSet<>(Arrays.asList(lengths)));
        check("a's, then a missing letter", same, new String[] {"aaaaaaaaab"}, Set.of());
        if (!perWord) {
            String[] many = new String[17_576];
            for (int i = 0; i < many.length; i++) many[i] = "aaaaaaa" + (char) ('a' + i / 676) + (char) ('a' + i / 26 % 26) + (char) ('a' + i % 26);
            check("17,576 words with the same start", same, many, Set.of("aaaaaaaaaa"));
        }
        // 12 x 12 with 30,000 words: read off the board or random
        Random random = new Random(269);
        for (int letters : new int[] {3, 26}) {
            char[][] board = random(random, 12, 12, letters);
            Set<String> words = new HashSet<>();
            while (words.size() < 30_000) words.add(random.nextBoolean() ? walk(random, board, 1 + random.nextInt(10)) : text(random, 4 + random.nextInt(7), letters));
            String[] list = words.toArray(new String[0]);
            Arrays.sort(list);
            check("30,000 words, " + letters + " letters", board, list, expected(board, list));
        }

        for (int t = 0; t < 3000; t++) {
            int letters = 1 + random.nextInt(4);
            char[][] board = random(random, 1 + random.nextInt(4), 1 + random.nextInt(4), letters);
            Set<String> words = new HashSet<>();
            for (int k = 1 + random.nextInt(12); k > 0; k--) {
                words.add(random.nextBoolean() ? walk(random, board, 1 + random.nextInt(7)) : text(random, 1 + random.nextInt(5), letters));
            }
            String[] list = words.toArray(new String[0]);
            check("random " + t + " " + Arrays.deepToString(board) + " " + words, board, list, expected(board, list));
        }
        System.out.println("PASS " + cases + " cases");
    }

    static char[][] random(Random random, int rows, int cols, int letters) {
        char[][] board = new char[rows][];
        for (int r = 0; r < rows; r++) board[r] = text(random, cols, letters).toCharArray();
        return board;
    }

    static String text(Random random, int length, int letters) {
        StringBuilder w = new StringBuilder();
        while (w.length() < length) w.append((char) ('a' + random.nextInt(letters)));
        return w.toString();
    }

    /** Letters along a random walk; it may use a cell twice, so the word is not always on the board. */
    static String walk(Random random, char[][] board, int length) {
        int r = random.nextInt(board.length), c = random.nextInt(board[0].length);
        StringBuilder w = new StringBuilder().append(board[r][c]);
        for (int tries = 0; w.length() < length && tries < 40; tries++) {
            int nr = r + random.nextInt(3) - 1, nc = c + random.nextInt(3) - 1;
            if (Math.abs(nr - r) + Math.abs(nc - c) != 1 || nr < 0 || nr == board.length || nc < 0 || nc == board[0].length) continue;
            r = nr;
            c = nc;
            w.append(board[r][c]);
        }
        return w.toString();
    }
}
