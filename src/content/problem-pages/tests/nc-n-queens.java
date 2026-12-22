import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tests for every "class Solution" on the N-Queens page (run by `npm run problems:verify`).
 * The boards may come in any order: they are compared as a set with a separate brute force (all
 * orders of the columns, made by swapping), and each board is checked square by square. Every legal n
 * from 1 to 9 is tested. The first approach (method "fill") builds n^n boards, which is 387 million
 * for n = 9, so it stops at n = 8.
 */
class Tests {
    static int cases = 0;

    static void orders(int[] p, int fixed, Set<List<String>> out) {
        if (fixed == p.length) {
            for (int i = 0; i < p.length; i++) {
                for (int j = i + 1; j < p.length; j++) {
                    if (p[i] + i == p[j] + j || p[i] - i == p[j] - j) return;
                }
            }
            List<String> board = new ArrayList<>();
            for (int c : p) board.add(".".repeat(c) + "Q" + ".".repeat(p.length - 1 - c));
            out.add(board);
            return;
        }
        for (int i = fixed; i < p.length; i++) {
            int t = p[fixed];
            p[fixed] = p[i];
            p[i] = t;
            orders(p, fixed + 1, out);
            p[i] = p[fixed];
            p[fixed] = t;
        }
    }

    /** Null if the answer is right for n, otherwise what is wrong with it. */
    static String problem(int n, List<List<String>> boards) {
        for (List<String> board : boards) {
            if (board.size() != n) return "a board with " + board.size() + " rows: " + board;
            for (int r = 0; r < n; r++) {
                if (!board.get(r).matches("[.Q]{" + n + "}")) return "a bad row: " + board;
                for (int c = 0; c < n; c++) {
                    if (board.get(r).charAt(c) != 'Q') continue;
                    for (int r2 = 0; r2 < n; r2++) {
                        for (int c2 = 0; c2 < n; c2++) {
                            boolean same = r == r2 && c == c2;
                            boolean line = r == r2 || c == c2 || Math.abs(r - r2) == Math.abs(c - c2);
                            if (!same && line && board.get(r2).charAt(c2) == 'Q') return "queens attack: " + board;
                        }
                    }
                }
            }
        }
        Set<List<String>> got = new HashSet<>(boards), want = new HashSet<>();
        if (got.size() != boards.size()) return "a board appears twice";
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = i;
        orders(p, 0, want);
        return got.equals(want) ? null : "expected " + want.size() + " boards but got " + got.size();
    }

    static void check(Solution solution, int n) {
        if (n < 1 || n > 9) throw new IllegalStateException("bad test case: n = " + n);
        List<List<String>> boards = solution.solveNQueens(n);
        String wrong = problem(n, boards);
        if (wrong != null) throw new AssertionError("n = " + n + ": " + wrong);
        // The boards must be independent lists: changing one leaves the others alone
        if (boards.size() > 1) {
            List<String> second = new ArrayList<>(boards.get(1));
            boards.get(0).set(0, "changed");
            if (!boards.get(1).equals(second)) throw new AssertionError("n = " + n + ": the boards share a list");
        }
        cases++;
    }

    static void rejects(int n, List<List<String>> boards) {
        if (problem(n, boards) == null) throw new IllegalStateException("the checker accepted " + boards);
    }

    public static void main(String[] args) {
        List<String> a = List.of(".Q..", "...Q", "Q...", "..Q."), b = List.of("..Q.", "Q...", "...Q", ".Q..");
        rejects(4, List.of(a));
        rejects(4, List.of(a, a));
        rejects(4, List.of(a, b, List.of("Q...", "..Q.", "....", ".Q..")));
        rejects(4, List.of(a, List.of("Q...", ".Q..", "..Q.", "...Q")));
        if (problem(4, List.of(b, a)) != null) throw new AssertionError("the order of the boards must not matter");
        for (int bad : new int[] {0, 10}) {
            boolean refused = false;
            try {
                check(new Solution(), bad);
            } catch (IllegalStateException e) {
                refused = true;
            }
            if (!refused) throw new AssertionError("n = " + bad + " was not refused");
        }

        int most = 9;
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("fill")) most = 8;
        // Every legal input: the examples 4 and 1, the edge cases 1, 2, 3 and 9
        for (int n = 1; n <= most; n++) check(new Solution(), n);
        // The same object used again: nothing may be left over from an earlier call
        Solution again = new Solution();
        for (int n : new int[] {6, 4, 1, 5, 2, 4}) check(again, n);
        System.out.println("PASS " + cases + " cases");
    }
}
