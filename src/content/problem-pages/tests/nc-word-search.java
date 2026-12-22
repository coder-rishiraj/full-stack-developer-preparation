import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Word Search page (run by `npm run problems:verify`).
 * Expected answers come from an independent search without recursion: it keeps all paths that spell
 * the first i letters, each as (set of cells as bits, last cell), and extends them letter by letter.
 * The first rung (method "walk") builds every path of the word's length, so it gets a case only if
 * cells * 4 * 3^(L-2) is at most 300,000. All others get the 6 x 6 worst case with 15 letters too.
 * After every call the board must be unchanged.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    record Path(long cells, int last) {}

    static boolean expected(char[][] board, String word) {
        int rows = board.length, cols = board[0].length;
        Set<Path> paths = new HashSet<>();
        for (int cell = 0; cell < rows * cols; cell++) {
            if (board[cell / cols][cell % cols] == word.charAt(0)) paths.add(new Path(1L << cell, cell));
        }
        for (int i = 1; i < word.length() && !paths.isEmpty(); i++) {
            Set<Path> longer = new HashSet<>();
            for (Path path : paths) {
                for (int cell = 0; cell < rows * cols; cell++) {
                    int distance = Math.abs(cell / cols - path.last() / cols) + Math.abs(cell % cols - path.last() % cols);
                    if (distance == 1 && (path.cells() >> cell & 1) == 0 && board[cell / cols][cell % cols] == word.charAt(i)) {
                        longer.add(new Path(path.cells() | 1L << cell, cell));
                    }
                }
            }
            paths = longer;
        }
        return !paths.isEmpty();
    }

    static char[][] board(String... rows) {
        char[][] board = new char[rows.length][];
        for (int r = 0; r < rows.length; r++) board[r] = rows[r].toCharArray();
        return board;
    }

    static void validate(char[][] board, String word) {
        if (board.length < 1 || board.length > 6) throw new IllegalStateException("bad test case: " + board.length + " rows");
        for (char[] row : board) {
            if (row.length < 1 || row.length > 6 || row.length != board[0].length) throw new IllegalStateException("bad test case: row length " + row.length);
            if (!new String(row).matches("[a-zA-Z]+")) throw new IllegalStateException("bad test case: letters " + new String(row));
        }
        if (!word.matches("[a-zA-Z]{1,15}")) throw new IllegalStateException("bad test case: word " + word);
    }

    static void check(boolean want, String word, char[][] board) {
        validate(board, word);
        if (slow && board.length * board[0].length * 4 * Math.pow(3, word.length() - 2) > 300_000) return;
        char[][] given = new char[board.length][];
        for (int r = 0; r < board.length; r++) given[r] = board[r].clone();
        boolean got = new Solution().exist(given, word);
        if (got != want) throw new AssertionError(Arrays.deepToString(board) + ", " + word + ": expected " + want + " but got " + got);
        if (!Arrays.deepEquals(given, board)) throw new AssertionError("the board was changed: " + Arrays.deepToString(given));
        cases++;
    }

    static void check(boolean onPage, String word, String... rows) {
        if (expected(board(rows), word) != onPage) throw new IllegalStateException("the page is wrong about " + word);
        check(onPage, word, board(rows));
    }

    static void refuse(String word, String... rows) {
        try {
            check(false, word, board(rows));
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + word);
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("walk")) slow = true;
        }
        refuse("", "AB");
        refuse("ABCDEFGHIJKLMNOP", "AB");
        refuse("A", "ABCDEFG");
        refuse("A", "AB", "A");
        refuse("A", "A#");

        // Examples, dry runs, edge cases and traces on the page
        String[] official = {"ABCE", "SFCS", "ADEE"};
        check(true, "ABCCED", official);
        check(true, "SEE", official);
        check(false, "ABCB", official);
        String[] small = {"AAB", "CAA", "BCA"};
        check(true, "AACA", small);
        check(true, "AACB", small);
        check(true, "BCAA", small);
        check(true, "A", "A");
        check(false, "B", "A");
        check(false, "AA", "A");
        check(false, "ABA", "AB");
        check(false, "ab", "AB");
        check(false, "AAAA", "AAA");
        check(true, "ABCDEF", "ABCDEF");
        check(true, "FEDCBA", "ABCDEF");
        check(true, "ABC", "A", "B", "C");
        check(false, "AD", "AB", "CD");

        // The 6 x 6 cases whose call counts are on the page
        String[] same = {"AAAAAA", "AAAAAA", "AAAAAA", "AAAAAA", "AAAAAA", "AAAAAA"};
        String[] corner = {"BCAAAA", "CAAAAA", "AAAAAA", "AAAAAA", "AAAAAA", "AAAAAA"};
        String[] open = {"BAAAAA", "AAAAAA", "AAAAAA", "AAAAAA", "AAAAAA", "AAAAAA"};
        check(false, "AAAAAAAAAAAAAAB", board(same));
        check(true, "AAAAAAAAAAAAAAA", board(same));
        check(false, "AAAAAAAAAAAAAAB", board(corner));
        check(false, "AAAAAAABAAAAAAA", board(corner));
        check(true, "AAAAAAAAAAAAAAB", board(open));

        // Random boards: random words, and words read off a random walk
        Random random = new Random(19);
        for (int t = 0; t < 4000; t++) {
            int size = slow ? 3 : 6;
            char[][] board = new char[1 + random.nextInt(size)][1 + random.nextInt(size)];
            int letters = 2 + random.nextInt(4);
            for (char[] row : board) {
                for (int c = 0; c < row.length; c++) row[c] = "AbCDe".charAt(random.nextInt(letters));
            }
            int length = 1 + random.nextInt(slow ? 7 : 9);
            StringBuilder word = new StringBuilder();
            int r = random.nextInt(board.length), c = random.nextInt(board[0].length);
            while (word.length() < length) {
                word.append(t % 2 == 0 ? board[r][c] : "AbCDe".charAt(random.nextInt(letters)));
                int nr = r + random.nextInt(3) - 1, nc = c + random.nextInt(3) - 1;
                if (Math.abs(nr - r) + Math.abs(nc - c) == 1 && nr >= 0 && nr < board.length && nc >= 0 && nc < board[0].length) {
                    r = nr;
                    c = nc;
                } else if (t % 2 == 0) {
                    word.setLength(word.length() - 1);
                    if (board.length * board[0].length == 1) break;
                }
            }
            if (word.length() == 0) word.append('A');
            check(expected(board, word.toString()), word.toString(), board);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
