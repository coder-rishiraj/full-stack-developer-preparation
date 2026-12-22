import java.lang.reflect.Method;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Valid Parenthesis String page (run by
 * `npm run problems:verify`). Two independent judges: for up to 8 stars, every one of the 3^k readings
 * is written out and checked; for longer strings, a table over all substrings follows the
 * grammar (valid = empty, or star alone, or "(" valid ")" valid). The recursion of the first rung
 * (method "canFinish") can need more than 3^k calls for k stars and gets at most 12 stars.
 */
class Tests {
    static int cases = 0;
    static int maxStars = 100;

    static void validate(String s) {
        if (s.length() < 1 || s.length() > 100) throw new IllegalStateException("bad length: " + s.length());
        for (char c : s.toCharArray()) {
            if (c != '(' && c != ')' && c != '*') throw new IllegalStateException("bad character: " + c);
        }
    }

    static int stars(String s) {
        int k = 0;
        for (char c : s.toCharArray()) if (c == '*') k++;
        return k;
    }

    static boolean byReadings(String s) {
        int all = (int) Math.pow(3, stars(s));
        for (int code = 0; code < all; code++) {
            int open = 0, x = code;
            boolean ok = true;
            for (int i = 0; i < s.length() && ok; i++) {
                char c = s.charAt(i);
                if (c == '*') {
                    open += x % 3 - 1;
                    x /= 3;
                } else {
                    open += c == '(' ? 1 : -1;
                }
                ok = open >= 0;
            }
            if (ok && open == 0) return true;
        }
        return false;
    }

    static boolean byGrammar(String s) {
        int n = s.length();
        boolean[][] valid = new boolean[n + 1][n + 1];   // valid[i][j]: s[i..j) can be made valid
        for (int i = n; i >= 0; i--) {
            valid[i][i] = true;
            for (int j = i + 1; j <= n; j++) {
                boolean ok = s.charAt(i) == '*' && valid[i + 1][j];
                for (int k = i + 1; k < j && !ok; k++) {
                    ok = s.charAt(i) != ')' && s.charAt(k) != '(' && valid[i + 1][k] && valid[k + 1][j];
                }
                valid[i][j] = ok;
            }
        }
        return valid[0][n];
    }

    static void check(String s) {
        validate(s);
        boolean want = byGrammar(s);
        if (stars(s) <= 8 && byReadings(s) != want) throw new IllegalStateException("the judges disagree on " + s);
        if (stars(s) > maxStars) return;
        boolean got = new Solution().checkValidString(s);
        if (got != want) throw new AssertionError(s + ": expected " + want + " but got " + got);
        cases++;
    }

    static void check(boolean want, String s) {
        validate(s);
        if (byGrammar(s) != want) throw new IllegalStateException("bad expected value for " + s);
        check(s);
    }

    static void refuse(String s) {
        try {
            check(true, s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s);
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("canFinish")) maxStars = 12;
        refuse("");
        refuse("(a)");
        refuse("(".repeat(101));
        refuse("(");                                     // a wrong expected value

        // Examples, dry runs, edge cases and mistakes on the page
        for (String s : new String[] {"()", "(*)", "(*))", "*)(*", "*", "**((**", "(((***", "*(*)", "(*)*", "((*)"}) check(true, s);
        for (String s : new String[] {"(", ")", "*(", ")*", "((*", "*)(", "**((", "())*", "(()*(", "*)))**"}) check(false, s);
        String fifty = "(".repeat(50) + ")".repeat(50);
        check(true, fifty);
        check(false, "(".repeat(100));
        check(false, ")".repeat(100));
        check(true, "*".repeat(100));
        check(true, "(".repeat(50) + "*".repeat(50));
        check(false, "*".repeat(50) + "(".repeat(50));
        check(true, "*".repeat(50) + ")".repeat(50));
        check(false, "(".repeat(51) + "*".repeat(49));
        check(true, "(".repeat(44) + ")".repeat(38) + "*".repeat(12) + "()()()");

        // Every string of up to 8 characters, and random long ones
        for (int n = 1; n <= 8; n++) {
            int all = (int) Math.pow(3, n);
            for (int code = 0; code < all; code++) {
                StringBuilder s = new StringBuilder();
                for (int i = 0, x = code; i < n; i++, x /= 3) s.append("()*".charAt(x % 3));
                check(s.toString());
            }
        }
        Random random = new Random(258);
        for (int t = 0; t < 1_500; t++) {
            int n = 9 + random.nextInt(t % 3 == 0 ? 92 : 20), few = 2 + random.nextInt(10);
            StringBuilder s = new StringBuilder();
            int open = 0;
            for (int i = 0; i < n; i++) {
                int left = n - i;
                char c = random.nextInt(few) == 0 ? '*' : open > 0 && (open >= left || random.nextBoolean()) ? ')' : '(';
                s.append(c);
                open += c == '(' ? 1 : c == ')' ? -1 : 0;
            }
            if (random.nextInt(3) == 0) s.setCharAt(random.nextInt(n), "()*".charAt(random.nextInt(3)));
            check(s.toString());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
