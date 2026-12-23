import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Evaluate Division page (run by `npm run problems:verify`).
 * Every case is built from hidden positive numbers, one per variable, so the equations never contradict each
 * other. The expected answer of a query is the quotient of the hidden numbers if both variables occur in the
 * equations and are connected (decided by repeated relabelling), and -1.0 otherwise. Answers are compared with a
 * relative tolerance of 10^-9. No approach is slow at these sizes
 * (20 equations, 20 queries). The three arguments must be unchanged after the call.
 */
class Tests {
    static int cases = 0;

    static List<List<String>> pairs(String text) {
        List<List<String>> out = new ArrayList<>();
        for (String pair : text.split(" ")) out.add(List.of(pair.split("/")));
        return out;
    }

    static void validate(List<List<String>> equations, double[] values, List<List<String>> queries) {
        if (equations.size() < 1 || equations.size() > 20 || values.length != equations.size()) throw new IllegalStateException("bad number of equations");
        if (queries.size() < 1 || queries.size() > 20) throw new IllegalStateException("bad number of queries");
        for (double v : values) if (!(v > 0.0 && v <= 20.0)) throw new IllegalStateException("bad value " + v);
        List<List<String>> all = new ArrayList<>(equations);
        all.addAll(queries);
        for (List<String> pair : all) {
            if (pair.size() != 2) throw new IllegalStateException("not a pair");
            for (String name : pair) if (!name.matches("[a-z0-9]{1,5}")) throw new IllegalStateException("bad name " + name);
        }
        // No contradiction: express everything through the hidden numbers found by repeated passes
        java.util.Map<String, Double> known = new java.util.HashMap<>();
        for (List<String> start : equations) {
            known.putIfAbsent(start.get(0), 1.0);
            for (int round = 0; round < equations.size(); round++) {
                for (int i = 0; i < values.length; i++) {
                    Double a = known.get(equations.get(i).get(0)), b = known.get(equations.get(i).get(1));
                    if (a != null && b == null) known.put(equations.get(i).get(1), a / values[i]);
                    if (a == null && b != null) known.put(equations.get(i).get(0), b * values[i]);
                    if (a != null && b != null && Math.abs(a / b / values[i] - 1) > 1e-6) throw new IllegalStateException("the equations contradict each other");
                }
            }
        }
    }

    static void check(double[] expected, double tolerance, List<List<String>> equations, double[] values, List<List<String>> queries) {
        validate(equations, values, queries);
        List<List<String>> e = List.copyOf(equations), q = List.copyOf(queries);
        double[] v = values.clone();
        double[] got = new Solution().calcEquation(equations, values, queries);
        if (got.length != expected.length) throw new AssertionError("wrong number of answers");
        for (int i = 0; i < got.length; i++) {
            boolean fine = expected[i] == -1.0 ? got[i] == -1.0 : Math.abs(got[i] - expected[i]) <= tolerance * expected[i];
            if (!fine) throw new AssertionError(equations + " " + Arrays.toString(values) + " " + queries.get(i) + ": expected " + expected[i] + ", got " + got[i]);
        }
        if (!e.equals(equations) || !q.equals(queries) || !Arrays.equals(v, values)) throw new AssertionError("an argument was changed");
        cases++;
    }

    static void check(double[] expected, String equations, double[] values, String queries) {
        check(expected, 1e-9, pairs(equations), values, pairs(queries));
    }

    static void refuse(String equations, double[] values, String queries) {
        try {
            validate(pairs(equations), values, pairs(queries));
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        check(new double[] {6, 0.5, -1, 1, -1}, "a/b b/c", new double[] {2, 3}, "a/c b/a a/e a/a x/x");
        check(new double[] {3.75, 0.4, 5, 0.2}, "a/b b/c bc/cd", new double[] {1.5, 2.5, 5}, "a/c c/b bc/cd cd/bc");
        check(new double[] {0.5, 2, -1, -1}, "a/b", new double[] {0.5}, "a/b b/a a/c x/y");
        check(new double[] {8, 0.125, -1, 1, -1}, "a/b b/c d/e", new double[] {2, 4, 5}, "a/c c/a a/d b/b x/x");      // the dry run
        // Edge cases of sections 3 and 7
        check(new double[] {-1, -1, 1}, "a/b", new double[] {3}, "a/x x/a b/b");
        check(new double[] {1, 2}, "a/a a/b", new double[] {1, 2}, "a/a a/b");
        check(new double[] {4, 0.25}, "a/b a/b b/a", new double[] {4, 4, 0.25}, "a/b b/a");
        check(new double[] {6, 3, 1.0 / 6}, "a/b b/c a/c", new double[] {2, 3, 6}, "a/c b/c c/a");
        check(new double[] {-1, 5, 0.2}, "a1/1a b2/2b", new double[] {2, 5}, "a1/2b b2/2b 2b/b2");
        check(new double[] {4, 2}, "b/a c/a d/b", new double[] {2, 8, 4}, "c/b b/a");
        check(new double[] {0.5}, "a/b c/b", new double[] {2, 4}, "a/c");

        refuse("a/b b/a", new double[] {2, 2}, "a/b");
        refuse("a/b b/c a/c", new double[] {2, 3, 5}, "a/b");
        refuse("a/b", new double[] {0}, "a/b");
        refuse("a/b", new double[] {20.5}, "a/b");
        refuse("a/B", new double[] {2}, "a/b");
        refuse("toolong/b", new double[] {2}, "a/b");

        // The longest chain with the largest and the smallest quotients
        for (double value : new double[] {20.0, 0.05}) {
            StringBuilder chain = new StringBuilder();
            double[] values = new double[20];
            Arrays.fill(values, value);
            for (int i = 0; i < 20; i++) chain.append(i == 0 ? "" : " ").append("v").append(i).append("/v").append(i + 1);
            check(new double[] {Math.pow(value, 20), Math.pow(value, -20), 1}, chain.toString(), values, "v0/v20 v20/v0 v7/v7");
        }

        Random rnd = new Random(29);
        int none = 0, total = 0;
        for (int t = 0; t < 4_000; t++) {
            int names = 2 + rnd.nextInt(t % 2 == 0 ? 6 : 24);
            double[] hidden = new double[names + 1];
            for (int i = 0; i < names; i++) hidden[i] = 1 + 3 * rnd.nextDouble();
            int count = 1 + rnd.nextInt(20);
            List<List<String>> equations = new ArrayList<>(), queries = new ArrayList<>();
            double[] values = new double[count];
            int[] group = new int[names + 1];
            boolean[] used = new boolean[names + 1];
            for (int i = 0; i <= names; i++) group[i] = i;
            for (int i = 0; i < count; i++) {
                int a = rnd.nextInt(names), b = rnd.nextInt(names);
                equations.add(List.of("v" + a, "v" + b));
                values[i] = hidden[a] / hidden[b];
                used[a] = used[b] = true;
                int from = group[a], to = group[b];
                for (int j = 0; j <= names; j++) if (group[j] == from) group[j] = to;
            }
            double[] expected = new double[1 + rnd.nextInt(20)];
            for (int i = 0; i < expected.length; i++) {
                int c = rnd.nextInt(names + 1), d = rnd.nextInt(names + 1);
                queries.add(List.of("v" + c, "v" + d));
                expected[i] = used[c] && used[d] && group[c] == group[d] ? hidden[c] / hidden[d] : -1.0;
                total++;
                if (expected[i] == -1.0) none++;
            }
            check(expected, 1e-9, equations, values, queries);
        }
        if (none < total / 10 || none > total * 9 / 10) throw new IllegalStateException("the random cases are one-sided");
        System.out.println("PASS " + cases + " cases");
    }
}
