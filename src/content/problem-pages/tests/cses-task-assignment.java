import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Task Assignment page (run by `npm run problems:verify`).
 * Any cheapest assignment is accepted: everyone gets one task, every task is given once, and the costs are added up
 * again. The right total comes from trying all orders (n up to 7), from a table over sets of tasks (n up to 12), or
 * from the way the input was built: cost = a number per row + a number per column + a rest that is 0 on a hidden
 * assignment and never negative.
 * Slow rungs: the program that tries all orders (a method "assign") only gets n up to 7, the one with a table over
 * sets (a method "fillTable") n up to 12.
 */
class Tests {
    static int cases = 0;
    static int sizeLimit = 200;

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

    /** Refuses input that the statement does not allow. */
    static void valid(int[][] cost) {
        int n = cost.length;
        if (n < 1 || n > 200) throw new IllegalStateException("bad n: " + n);
        for (int[] row : cost) {
            if (row.length != n) throw new IllegalStateException("bad row length");
            for (int c : row) if (c < 1 || c > 1000) throw new IllegalStateException("bad cost: " + c);
        }
    }

    static int allOrders(int[][] cost, int e, int used) {
        if (e == cost.length) return 0;
        int best = Integer.MAX_VALUE;
        for (int t = 0; t < cost.length; t++) {
            if ((used >> t & 1) == 0) best = Math.min(best, cost[e][t] + allOrders(cost, e + 1, used | 1 << t));
        }
        return best;
    }

    static int bySets(int[][] cost) {
        int n = cost.length;
        int[] best = new int[1 << n];
        Arrays.fill(best, 1_000_000);
        best[0] = 0;
        for (int set = 0; set < (1 << n) - 1; set++) {
            int e = Integer.bitCount(set);
            for (int t = 0; t < n; t++) {
                if ((set >> t & 1) == 0) best[set | 1 << t] = Math.min(best[set | 1 << t], best[set] + cost[e][t]);
            }
        }
        return best[(1 << n) - 1];
    }

    static String wrong(int want, int[][] cost, String output) {
        String[] got = output.trim().split("\\s+");
        int n = cost.length, sum = 0;
        if (!got[0].equals("" + want)) return "total " + got[0] + " instead of " + want;
        if (got.length != 1 + 2 * n) return "wrong number of lines";
        boolean[] people = new boolean[n + 1], tasks = new boolean[n + 1];
        for (int i = 1; i < got.length; i += 2) {
            int e = Integer.parseInt(got[i]), t = Integer.parseInt(got[i + 1]);
            if (e < 1 || e > n || t < 1 || t > n) return "bad line: " + e + " " + t;
            if (people[e] || tasks[t]) return "used twice: " + e + " " + t;
            people[e] = true;
            tasks[t] = true;
            sum += cost[e - 1][t - 1];
        }
        return sum == want ? null : "the assignment costs " + sum;
    }

    static void expect(int want, int[]... cost) throws Exception {
        valid(cost);
        int n = cost.length;
        if (n <= 7 && allOrders(cost, 0, 0) != want) throw new IllegalStateException("bad expected value");
        if (n <= 12 && bySets(cost) != want) throw new IllegalStateException("bad expected value");
        if (n > sizeLimit) return;
        StringBuilder text = new StringBuilder().append(n).append('\n');
        for (int[] row : cost) {
            for (int c : row) text.append(c).append(' ');
            text.append('\n');
        }
        String output = run(text.toString()), problem = wrong(want, cost, output);
        if (problem != null) throw new AssertionError((n <= 12 ? text + "printed " + output : "n = " + n) + ": " + problem);
        cases++;
    }

    static void refuse(int want, int[]... cost) throws Exception {
        try {
            expect(want, cost);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.toString(cost[0]));
    }

    static int[][] random(int n, int max, Random r) {
        int[][] cost = new int[n][n];
        for (int[] row : cost) for (int t = 0; t < n; t++) row[t] = 1 + r.nextInt(max);
        return cost;
    }

    /** cost = rowPart + columnPart + rest, and the rest is 0 on a hidden assignment. So its total is the smallest. */
    static void hidden(int n, int part, int rest, Random r) throws Exception {
        int[] task = new int[n], rowPart = new int[n], columnPart = new int[n];
        for (int i = 0; i < n; i++) {
            int j = r.nextInt(i + 1);
            task[i] = task[j];
            task[j] = i;
            rowPart[i] = 1 + r.nextInt(part);
            columnPart[i] = r.nextInt(part);
        }
        int[][] cost = new int[n][n];
        int total = 0;
        for (int e = 0; e < n; e++) {
            for (int t = 0; t < n; t++) cost[e][t] = rowPart[e] + columnPart[t] + (task[e] == t ? 0 : r.nextInt(rest + 1));
            total += cost[e][task[e]];
        }
        expect(total, cost);
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("assign")) sizeLimit = 7;
            if (m.getName().equals("fillTable")) sizeLimit = 12;
        }
        refuse(0, new int[] {0});
        refuse(1001, new int[] {1001});
        refuse(2, new int[] {1, 1}, new int[] {1});
        refuse(3, new int[] {1, 1}, new int[] {1, 1});      // wrong expected value
        int[][] small = {{1, 2}, {1, 5}};
        for (String output : new String[] {"6\n1 1\n2 2", "3\n1 1\n2 2", "3\n1 2", "3\n1 2\n1 2", "3\n2 2\n1 1", "3\n1 1\n2 1"}) {
            if (wrong(3, small, output) == null) throw new AssertionError("a wrong answer was accepted: " + output);
        }
        if (wrong(3, small, "3\n2 1\n1 2\n") != null) throw new AssertionError("a right answer was refused");

        // Examples, dry runs, edge cases
        expect(33, new int[] {17, 8, 16, 9}, new int[] {7, 15, 12, 19}, new int[] {6, 9, 10, 11}, new int[] {14, 7, 13, 10});
        expect(7, new int[] {2, 4, 8}, new int[] {3, 1, 2}, new int[] {1, 6, 6});
        expect(1, new int[] {1});
        expect(1000, new int[] {1000});
        expect(3, new int[] {1, 2}, new int[] {1, 5});
        expect(15, new int[] {5, 5, 5}, new int[] {5, 5, 5}, new int[] {5, 5, 5});
        expect(6, new int[] {1, 2, 3}, new int[] {1, 2, 3}, new int[] {1, 2, 3});
        expect(1002, new int[] {1, 1, 1000}, new int[] {1, 1, 1000}, new int[] {1, 1, 1000});

        Random r = new Random(45);
        for (int t = 0; t < 2500; t++) {
            int[][] cost = random(1 + r.nextInt(6), t % 3 == 0 ? 4 : t % 3 == 1 ? 20 : 1000, r);
            expect(allOrders(cost, 0, 0), cost);
        }
        for (int t = 0; t < 60; t++) {
            int[][] cost = random(7 + r.nextInt(6), t % 2 == 0 ? 10 : 1000, r);
            expect(bySets(cost), cost);
        }
        // The largest inputs
        int n = 200;
        hidden(n, 1, 998, r);
        hidden(n, 300, 5, r);
        hidden(n, 400, 200, r);
        hidden(n, 500, 1, r);
        int[][] most = new int[n][n];
        for (int[] row : most) Arrays.fill(row, 1000);
        expect(200_000, most);
        // "Stairs": with each new employee, everybody has to move. The labels 3 - 2e for the rows and 2t for the columns
        // are never above the cost, and equal to it for e = t. So 3 for each employee is the smallest total.
        int[][] stairs = new int[n][n];
        for (int e = 0; e < n; e++) {
            for (int t = 0; t < n; t++) {
                stairs[e][t] = e == t ? 3 : 1 + 4 * Math.abs(e - t - 1);
                if (stairs[e][t] < 3 - 2 * e + 2 * t) throw new IllegalStateException("bad labels");
            }
        }
        expect(3 * n, stairs);
        // The cost is a product of two rising factors, so the smallest total pairs large with small. Everybody moves
        // with each new employee. The products stay below 1000 for n = 31.
        int size = 31, total = 0;
        int[][] exact = new int[size][size];
        for (int e = 0; e < size; e++) {
            for (int t = 0; t < size; t++) exact[e][t] = 1 + e * t;
            total += 1 + e * (size - 1 - e);
        }
        expect(total, exact);
        System.out.println("PASS " + cases + " cases");
    }
}
