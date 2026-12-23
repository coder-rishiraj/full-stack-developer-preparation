import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Giant Pizza page (run by `npm run problems:verify`).
 * Any pizza that makes everybody happy is accepted: the printed symbols are checked against all wishes.
 * IMPOSSIBLE is accepted only if there is no pizza. For small inputs all pizzas are tried here. Large inputs
 * are built around a hidden pizza, or around a contradiction, so it is known whether there is a solution.
 * Slow rungs: the one that tries all pizzas (method "allHappy") gets at most 12 toppings. The one that
 * tries both values for each topping (method "decide") gets its worst case with 4,000 toppings only.
 */
class Tests {
    static int cases = 0;
    static int toppingLimit = Integer.MAX_VALUE;
    static boolean quadratic = false;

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

    /** A wish is x (topping x is good) or -x (topping x is bad). Two wishes in a row belong together. */
    static void valid(int m, int[] wishes) {
        int n = wishes.length / 2;
        if (m < 1 || m > 100_000) throw new IllegalStateException("bad m: " + m);
        if (wishes.length % 2 != 0 || n < 1 || n > 100_000) throw new IllegalStateException("bad n");
        for (int w : wishes) if (w == 0 || Math.abs(w) > m) throw new IllegalStateException("bad topping: " + w);
    }

    /** Returns the first family member that gets neither wish, or -1. */
    static int sad(boolean[] included, int[] wishes) {
        for (int i = 0; i < wishes.length; i += 2) {
            boolean first = included[Math.abs(wishes[i])] == wishes[i] > 0;
            boolean second = included[Math.abs(wishes[i + 1])] == wishes[i + 1] > 0;
            if (!first && !second) return i / 2 + 1;
        }
        return -1;
    }

    /** Tries all pizzas. */
    static boolean solvable(int m, int[] wishes) {
        for (int pizza = 0; pizza < 1 << m; pizza++) {
            boolean[] included = new boolean[m + 1];
            for (int x = 1; x <= m; x++) included[x] = (pizza >> (x - 1) & 1) == 1;
            if (sad(included, wishes) < 0) return true;
        }
        return false;
    }

    static void check(boolean possible, int m, int[] wishes) throws Exception {
        valid(m, wishes);
        if (m <= 12 && solvable(m, wishes) != possible) throw new IllegalStateException("bad expected value");
        if (m > toppingLimit) return;
        StringBuilder text = new StringBuilder().append(wishes.length / 2).append(' ').append(m).append('\n');
        for (int i = 0; i < wishes.length; i++) {
            text.append(wishes[i] > 0 ? "+ " : "- ").append(Math.abs(wishes[i])).append(i % 2 == 0 ? ' ' : '\n');
        }
        String got = run(text.toString()).trim();
        String shown = m > 12 ? "m = " + m : text + "-> " + got;
        if (got.equals("IMPOSSIBLE")) {
            if (possible) throw new AssertionError("there is a pizza: " + shown);
        } else {
            String[] symbols = got.split("\\s+");
            if (symbols.length != m) throw new AssertionError(symbols.length + " symbols: " + shown);
            boolean[] included = new boolean[m + 1];
            for (int x = 1; x <= m; x++) {
                if (!symbols[x - 1].matches("[+-]")) throw new AssertionError("bad symbol: " + shown);
                included[x] = symbols[x - 1].equals("+");
            }
            int member = sad(included, wishes);
            if (member >= 0) throw new AssertionError("member " + member + " is not happy: " + shown);
        }
        cases++;
    }

    /** The wishes as in the statement: "+ 1 - 2" and so on, all in one line. */
    static void expect(boolean possible, int m, String text) throws Exception {
        String[] t = text.trim().split("\\s+");
        int[] wishes = new int[t.length / 2];
        for (int i = 0; i < wishes.length; i++) {
            wishes[i] = Integer.parseInt(t[2 * i + 1]) * (t[2 * i].equals("+") ? 1 : -1);
        }
        check(possible, m, wishes);
    }

    static void refuse(boolean possible, int m, String text) throws Exception {
        try {
            expect(possible, m, text);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + m + " " + text);
    }

    static int[] random(int n, int m, Random r) {
        int[] wishes = new int[2 * n];
        for (int i = 0; i < 2 * n; i++) wishes[i] = (1 + r.nextInt(m)) * (r.nextBoolean() ? 1 : -1);
        return wishes;
    }

    /** At least one wish of each member is true for a hidden pizza. */
    static int[] planted(int n, int m, Random r) {
        boolean[] good = new boolean[m + 1];
        for (int x = 1; x <= m; x++) good[x] = r.nextBoolean();
        int[] wishes = random(n, m, r);
        for (int i = 0; i < 2 * n; i += 2) {
            int j = i + r.nextInt(2), x = Math.abs(wishes[j]);
            wishes[j] = good[x] ? x : -x;
        }
        return wishes;
    }

    /** The first topping is wished twice, so it must be on the pizza. It forces the next one, and so on. */
    static int[] chain(int m, boolean down, boolean contradiction) {
        int[] wishes = new int[2 * (contradiction ? m + 1 : m)];
        int first = down ? m : 1, last = down ? 1 : m;
        wishes[0] = wishes[1] = first;
        for (int x = 1; x < m; x++) {
            wishes[2 * x] = down ? -(x + 1) : -x;
            wishes[2 * x + 1] = down ? x : x + 1;
        }
        if (contradiction) wishes[2 * m] = wishes[2 * m + 1] = -last;
        return wishes;
    }

    /** Including any of the toppings 1..m/2 starts a chain through all others that fails at its end. */
    static int[] trap(int m) {
        int half = m / 2, used = 0;
        int[] wishes = new int[2 * m];
        for (int x = 1; x <= half; x++) {
            wishes[used++] = -x;
            wishes[used++] = half + 1;
        }
        for (int x = half + 1; x < m; x++) {
            wishes[used++] = -x;
            wishes[used++] = x + 1;
        }
        wishes[used++] = -m;
        wishes[used++] = -m;
        return wishes;
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("allHappy")) toppingLimit = 12;
            if (method.getName().equals("decide")) quadratic = true;
        }
        refuse(true, 0, "+ 1 + 1");
        refuse(true, 2, "+ 1 + 3");
        refuse(true, 2, "");
        refuse(true, 2, "+ 1 - 2 + 1");
        refuse(false, 2, "+ 1 - 2");                        // wrong expected value
        refuse(true, 1, "+ 1 + 1  - 1 - 1");

        // Examples, dry runs, edge cases
        expect(true, 5, "+ 1 + 2  - 1 + 3  + 4 - 2");
        expect(true, 3, "- 1 + 2  - 1 - 2  + 1 + 3  - 3 + 2");
        expect(false, 2, "+ 1 + 2  + 1 - 2  - 1 + 2  - 1 - 2");
        expect(true, 1, "+ 1 + 1");
        expect(true, 1, "- 1 - 1");
        expect(true, 1, "+ 1 - 1");
        expect(false, 1, "+ 1 + 1  - 1 - 1");
        expect(true, 4, "+ 3 + 3");
        expect(true, 2, "- 1 + 2  - 2 + 1");
        expect(true, 3, "+ 1 + 2  - 1 + 3  - 2 - 3");
        // The official CSES tests stored with this site
        expect(true, 10, "+ 2 - 9  - 5 - 9  - 9 - 6  - 9 - 6  - 5 + 2  - 6 - 10  - 9 + 1  - 10 - 9  - 6 - 9  - 6 + 1");
        expect(true, 10, "+ 2 - 5  + 1 - 6  - 10 - 6  - 4 - 5  + 2 - 6  - 5 - 6  + 9 + 8  - 5 - 3  - 7 + 8  - 7 - 10");
        expect(true, 10, "- 4 - 2  + 8 - 10  - 4 - 2  + 9 - 2  - 7 - 10  + 5 + 9  + 3 + 8  + 5 - 1  + 9 - 6  - 2 + 5");
        expect(false, 10, "+ 7 - 10  + 10 - 8  - 10 + 9  + 10 + 8  + 4 + 8  - 7 + 5  - 9 - 10  + 9 + 3  + 2 + 6  - 3 - 6");
        expect(true, 6, "- 3 + 6  - 6 + 3");
        expect(true, 3, "+ 1 - 2  - 1 + 2  + 1 + 3");
        expect(true, 2, "+ 1 + 2  - 1 + 2  - 1 - 2");
        expect(true, 6, "+ 1 - 3  + 4 - 2  - 2 + 5  - 6 + 3  + 3 - 6  - 3 - 4  - 4 + 5  + 6 - 4  - 5 - 2  + 1 + 6  - 1 + 6");
        expect(true, 3, "- 1 - 3  - 1 - 1  + 1 + 3");
        expect(true, 3, "+ 1 + 3  + 1 - 2  + 1 + 2  - 1 - 3");
        expect(false, 2, "- 1 + 2  - 2 + 1  - 1 - 1  + 2 + 2");
        expect(true, 3, "+ 1 - 2  + 1 + 2  + 1 + 3  + 3 + 2  - 3 + 2  + 3 - 2  + 3 - 2  + 3 - 2  + 3 - 2  + 3 - 2");
        Random r = new Random(44);
        for (int t = 0; t < 3000; t++) {
            int m = 1 + r.nextInt(7);
            int[] wishes = random(1 + r.nextInt(2 * m + 2), m, r);
            check(solvable(m, wishes), m, wishes);
        }
        for (int t = 0; t < 40; t++) {
            int m = 1 + r.nextInt(400);
            check(true, m, planted(1 + r.nextInt(3 * m), m, r));
        }
        check(true, 4_000, trap(4_000));
        // The largest inputs
        int n = 100_000;
        for (int m : new int[] {1_000, 50_000, n}) check(true, m, planted(n, m, r));
        check(true, n, chain(n, false, false));
        check(true, n, chain(n, true, false));
        check(false, n - 1, chain(n - 1, false, true));
        check(false, n - 1, chain(n - 1, true, true));
        if (!quadratic) check(true, n, trap(n));
        System.out.println("PASS " + cases + " cases");
    }
}
