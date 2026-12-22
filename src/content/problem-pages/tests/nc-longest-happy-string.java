import java.lang.reflect.Method;

/**
 * Tests for every "class Solution" on the Longest Happy String page (run by `npm run problems:verify`).
 * Any longest happy string is accepted. The greatest length comes from an exhaustive search for small
 * counts and from a table over (copies left, end of the text) up to 14 of each letter; the length
 * formula of the page is checked against both and then used for the large cases. The rung that tries
 * every string (method "extend") only gets cases with a + b + c <= 9 or with very few strings.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    static void requireValid(int a, int b, int c) {
        boolean ok = a >= 0 && b >= 0 && c >= 0 && a <= 100 && b <= 100 && c <= 100 && a + b + c > 0;
        if (!ok) throw new IllegalStateException("bad test case: " + a + ", " + b + ", " + c);
    }

    static int exhaustive(int[] left, String text) {
        int best = text.length();
        for (int x = 0; x < 3; x++) {
            String longer = text + (char) ('a' + x);
            if (left[x] == 0 || longer.endsWith("aaa") || longer.endsWith("bbb") || longer.endsWith("ccc")) continue;
            left[x]--;
            best = Math.max(best, exhaustive(left, longer));
            left[x]++;
        }
        return best;
    }

    static int formula(int a, int b, int c) {
        int most = Math.max(a, Math.max(b, c)), others = a + b + c - most;
        return others + Math.min(most, 2 * (others + 1));
    }

    static void check(int a, int b, int c) {
        requireValid(a, b, c);
        if (slow && a + b + c > 9 && a + b > 1) return;
        String name = "a = " + a + ", b = " + b + ", c = " + c;
        String got = new Solution().longestDiverseString(a, b, c);
        if (got == null) throw new AssertionError(name + ": got null");
        int[] used = new int[3];
        for (int i = 0; i < got.length(); i++) {
            int x = got.charAt(i) - 'a';
            if (x < 0 || x > 2) throw new AssertionError(name + ": wrong letter in " + got);
            used[x]++;
        }
        if (used[0] > a || used[1] > b || used[2] > c) throw new AssertionError(name + ": too many copies in " + got);
        if (got.contains("aaa") || got.contains("bbb") || got.contains("ccc")) {
            throw new AssertionError(name + ": three in a row in " + got);
        }
        if (got.length() != formula(a, b, c)) {
            throw new AssertionError(name + ": length " + got.length() + " instead of " + formula(a, b, c) + ": " + got);
        }
        cases++;
    }

    static void refuse(int a, int b, int c) {
        try {
            requireValid(a, b, c);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + a + ", " + b + ", " + c);
    }

    /** Longest continuation by a table; compared with the formula for every start with at most 14 of each. */
    static void checkFormula() {
        int m = 15;
        int[][][][][] more = new int[m][m][m][4][3];   // last letter (3: none) and its run
        for (int a = 0; a < m; a++) for (int b = 0; b < m; b++) for (int c = 0; c < m; c++) {
            int[] left = {a, b, c};
            for (int last = 0; last < 4; last++) for (int run = 0; run < 3; run++) {
                for (int x = 0; x < 3; x++) {
                    if (left[x] == 0 || (x == last && run == 2)) continue;
                    int then = more[a - (x == 0 ? 1 : 0)][b - (x == 1 ? 1 : 0)][c - (x == 2 ? 1 : 0)][x][x == last ? run + 1 : 1];
                    more[a][b][c][last][run] = Math.max(more[a][b][c][last][run], 1 + then);
                }
            }
            if (more[a][b][c][3][0] != formula(a, b, c)) throw new IllegalStateException("formula " + a + " " + b + " " + c);
            if (a + b + c <= 8 && exhaustive(left, "") != formula(a, b, c)) throw new IllegalStateException("formula " + a + " " + b + " " + c);
        }
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("extend")) slow = true;
        refuse(0, 0, 0);
        refuse(101, 1, 1);
        refuse(-1, 2, 2);
        checkFormula();

        // Examples, dry runs, edge cases and traces on the page
        check(1, 1, 7);
        check(7, 1, 0);
        check(1, 0, 3);
        check(0, 0, 5);
        check(1, 0, 0);
        check(2, 2, 1);
        check(1, 2, 3);
        check(0, 3, 8);
        check(1, 1, 6);
        check(0, 0, 100);
        check(1, 0, 100);

        for (int a = 0; a <= 14; a++) for (int b = 0; b <= 14; b++) for (int c = 0; c <= 14; c++) {
            if (a + b + c > 0 && (a + b + c <= 9 || (a + 2 * b + 3 * c) % 7 == 0)) check(a, b, c);
        }
        for (int a : new int[] {0, 1, 49, 100}) for (int b : new int[] {0, 24, 100}) check(a, b, 100);
        check(100, 100, 99);
        check(100, 24, 25);
        check(100, 24, 24);
        System.out.println("PASS " + cases + " cases");
    }
}
