import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Critical Cities page (run by `npm run problems:verify`).
 * Small networks are compared with a reference that goes through every route without repeated cities and
 * intersects them. Middle-sized ones are compared with dominator sets that are refined until nothing
 * changes. Neither shares code with the page. For the largest networks the answer follows from the shape.
 * Slow rungs: the two that search once per city (method "reaches") get at most 2,000 cities.
 */
class Tests {
    static int cases = 0;
    static int nodeLimit = Integer.MAX_VALUE;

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

    static boolean goalReachable(int n, int[] ends) {
        boolean[] seen = new boolean[n + 1];
        seen[1] = true;
        for (boolean more = true; more; ) {
            more = false;
            for (int i = 0; i < ends.length; i += 2) {
                if (seen[ends[i]] && !seen[ends[i + 1]]) more = seen[ends[i + 1]] = true;
            }
        }
        return seen[n];
    }

    static void validate(int n, int[] ends) {
        if (n < 2 || n > 100_000) throw new IllegalStateException("bad n: " + n);
        if (ends.length < 2 || ends.length > 400_000 || ends.length % 2 != 0) throw new IllegalStateException("bad m");
        for (int v : ends) if (v < 1 || v > n) throw new IllegalStateException("bad city: " + v);
        if (!goalReachable(n, ends)) throw new IllegalStateException("no route from 1 to n");
    }

    /** Goes through all routes without repeated cities, as bit sets, and intersects those that end in n. */
    static int common(int n, int[] ends, int at, int used) {
        if (at == n) return used;
        int all = -1;
        for (int i = 0; i < ends.length; i += 2) {
            if (ends[i] == at && (used >> ends[i + 1] & 1) == 0) all &= common(n, ends, ends[i + 1], used | 1 << ends[i + 1]);
        }
        return all;
    }

    /** dom[v] = cities on every route to v: v itself, and what all cities with a flight to v have in common. */
    static boolean[] dominators(int n, int[] ends) {
        boolean[][] dom = new boolean[n + 1][];              // null = not reached yet
        dom[1] = new boolean[n + 1];
        dom[1][1] = true;
        for (boolean more = true; more; ) {
            more = false;
            for (int i = 0; i < ends.length; i += 2) {
                int a = ends[i], b = ends[i + 1];
                if (dom[a] == null || a == b) continue;
                if (dom[b] == null) {
                    dom[b] = dom[a].clone();
                    dom[b][b] = more = true;
                    continue;
                }
                for (int c = 1; c <= n; c++) {
                    if (dom[b][c] && c != b && !dom[a][c]) {
                        dom[b][c] = false;
                        more = true;
                    }
                }
            }
        }
        return dom[n];
    }

    static String text(boolean[] critical) {
        StringBuilder list = new StringBuilder();
        int count = 0;
        for (int c = 1; c < critical.length; c++) {
            if (!critical[c]) continue;
            count++;
            list.append(' ').append(c);
        }
        return count + list.toString();
    }

    static void compare(int n, int[] ends, String want) throws Exception {
        if (n > nodeLimit) return;
        StringBuilder input = new StringBuilder().append(n).append(' ').append(ends.length / 2).append('\n');
        for (int i = 0; i < ends.length; i += 2) input.append(ends[i]).append(' ').append(ends[i + 1]).append('\n');
        String got = run(input.toString()).trim().replaceAll("\\s+", " ");
        if (!got.equals(want)) {
            throw new AssertionError("n = " + n + (n <= 12 ? " " + Arrays.toString(ends) + ": expected " + want + ", got " + got : ""));
        }
        cases++;
    }

    static void check(int n, int... ends) throws Exception {
        validate(n, ends);
        boolean[] want = dominators(n, ends);
        if (n <= 9) {
            int bits = common(n, ends, 1, 2);
            for (int c = 1; c <= n; c++) if (want[c] != ((bits >> c & 1) == 1)) throw new IllegalStateException("references differ");
        }
        compare(n, ends, text(want));
    }

    static void expect(String want, int n, int... ends) throws Exception {
        validate(n, ends);
        if (!text(dominators(n, ends)).equals(want)) throw new IllegalStateException("bad expected value " + want);
        compare(n, ends, want);
    }

    static void refuse(int n, int... ends) throws Exception {
        try {
            check(n, ends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + n + " " + Arrays.toString(ends));
    }

    /** A chain through some cities, plus flights that go at most `reach` places forward, or any way back. */
    static int[] random(int n, int extra, int reach, Random r) {
        int[] name = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            int j = 1 + r.nextInt(i);
            name[i] = name[j];
            name[j] = i;
        }
        for (int i = 1; i <= n; i++) if (name[i] == 1) { name[i] = name[1]; name[1] = 1; }
        for (int i = 1; i <= n; i++) if (name[i] == n) { name[i] = name[n]; name[n] = n; }
        int m = n - 1 + extra;
        int[] ends = new int[2 * m];
        for (int i = 0; i < m; i++) {
            int a = i < n - 1 ? i + 1 : 1 + r.nextInt(n);
            int b = i < n - 1 ? a + 1 : r.nextInt(3) == 0 ? 1 + r.nextInt(a) : Math.min(n, a + r.nextInt(reach + 1));
            ends[2 * i] = name[a];
            ends[2 * i + 1] = name[b];
        }
        for (int i = m - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            for (int k = 0; k < 2; k++) {
                int t = ends[2 * i + k];
                ends[2 * i + k] = ends[2 * j + k];
                ends[2 * j + k] = t;
            }
        }
        return ends;
    }

    static String range(int from, int to, int step) {
        StringBuilder s = new StringBuilder();
        int count = 0;
        for (int v = from; v <= to; v += step) {
            s.append(' ').append(v);
            count++;
        }
        return count + s.toString();
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("reaches")) nodeLimit = 2_000;
        refuse(1, 1, 1);
        refuse(3, 1, 2);
        refuse(2, 2, 1);
        refuse(2, 1, 3);

        // Examples, dry runs, edge cases, and the examples for mistakes
        expect("3 1 2 5", 5, 1, 2, 2, 3, 2, 4, 3, 5, 4, 5);
        expect("4 1 3 5 10", 10, 1, 5, 5, 6, 6, 2, 2, 3, 3, 10, 5, 4, 4, 7, 7, 2, 6, 8, 8, 9, 9, 3, 3, 5);
        expect("2 1 2", 2, 1, 2);
        expect("2 1 2", 2, 1, 1, 1, 2, 2, 1, 1, 2);
        expect("2 1 4", 4, 1, 2, 2, 3, 3, 4, 1, 4);
        expect("4 1 2 3 4", 4, 1, 3, 3, 2, 2, 4, 2, 1, 4, 3);
        expect("3 1 2 5", 5, 1, 2, 2, 5, 2, 3, 3, 4, 4, 2);
        expect("3 1 2 3", 3, 1, 2, 2, 3, 3, 1);
        expect("3 1 2 3", 3, 1, 2, 2, 3, 2, 1);
        expect("4 1 2 3 4", 4, 1, 2, 2, 1, 3, 4, 2, 3);
        expect("4 1 2 3 4", 4, 1, 2, 2, 3, 3, 4);
        // The official CSES tests stored with this site
        expect("47 1 2 3 4 5 7 9 10 15 16 17 18 19 21 22 27 34 37 38 40 44 45 46 47 50 51 52 53 54 "
                + "55 64 72 73 74 79 80 81 82 87 88 89 90 91 95 96 99 100", 100,
                75, 76, 17, 18, 54, 55, 63, 64, 38, 39, 97, 98, 4, 5, 88, 87, 23, 24, 92, 93, 25, 26, 47, 50,
                45, 46, 29, 30, 1, 2, 35, 36, 9, 10, 44, 40, 22, 23, 61, 63, 96, 97, 68, 70, 69, 70, 79, 80,
                69, 66, 58, 54, 65, 69, 50, 46, 49, 50, 70, 71, 25, 27, 15, 16, 78, 79, 24, 23, 14, 12, 62, 64,
                51, 49, 65, 66, 72, 70, 47, 48, 85, 83, 96, 98, 30, 31, 23, 19, 57, 58, 39, 37, 84, 85, 7, 9,
                27, 31, 34, 35, 5, 7, 31, 28, 12, 13, 58, 56, 52, 53, 55, 56, 62, 63, 80, 77, 71, 72, 77, 75,
                21, 22, 84, 83, 71, 70, 89, 90, 37, 38, 66, 63, 73, 74, 92, 91, 60, 64, 58, 62, 34, 30, 27, 28,
                95, 91, 55, 59, 66, 67, 91, 88, 47, 45, 85, 86, 22, 26, 10, 7, 67, 68, 86, 87, 10, 11, 30, 34,
                76, 77, 72, 73, 81, 78, 75, 79, 99, 100, 19, 20, 20, 17, 10, 14, 74, 75, 24, 22, 73, 72, 91,
                92, 33, 34, 100, 99, 69, 71, 53, 51, 64, 65, 18, 19, 61, 62, 34, 37, 82, 84, 68, 69, 33, 29,
                98, 99, 78, 74, 79, 75, 28, 29, 6, 7, 7, 8, 6, 2, 20, 21, 87, 88, 56, 57, 36, 37, 93, 89, 2, 3,
                32, 33, 31, 32, 3, 4, 28, 26, 83, 82, 70, 72, 59, 60, 8, 9, 84, 86, 39, 40, 93, 94, 4, 2, 60,
                63, 43, 44, 83, 85, 91, 95, 70, 69, 13, 9, 53, 54, 5, 6, 64, 67, 12, 11, 60, 61, 94, 95, 11,
                10, 90, 86, 82, 83, 46, 47, 84, 80, 88, 89, 19, 21, 52, 50, 80, 81, 11, 12, 8, 4, 86, 82, 73,
                69, 95, 96, 50, 51, 42, 43, 48, 45, 6, 5, 98, 97, 97, 95, 38, 40, 48, 49, 74, 76, 68, 65, 57,
                55, 18, 15, 51, 52, 92, 90, 81, 82, 83, 84, 84, 87, 92, 94, 90, 91, 43, 40, 22, 20, 77, 78, 40,
                41, 41, 42, 97, 94, 21, 20, 12, 15, 58, 59, 16, 17, 37, 34, 44, 45, 70, 68, 22, 18, 24, 25, 73,
                70, 97, 99, 26, 27, 31, 34, 14, 15, 13, 14, 19, 15, 40, 44);
        expect("19 1 4 5 6 16 17 21 24 25 26 30 65 66 67 68 69 81 93 100", 100,
                10, 6, 55, 52, 69, 71, 50, 51, 93, 97, 37, 38, 35, 36, 93, 95, 45, 44, 54, 59, 100, 98, 41, 40,
                76, 81, 75, 71, 1, 4, 59, 62, 46, 51, 75, 76, 85, 86, 92, 91, 19, 17, 44, 45, 1, 2, 14, 15, 22,
                21, 74, 79, 64, 65, 9, 11, 68, 69, 7, 8, 21, 24, 36, 37, 93, 88, 17, 18, 76, 72, 90, 92, 87,
                89, 75, 74, 83, 84, 96, 95, 82, 83, 9, 10, 41, 46, 31, 32, 54, 55, 58, 59, 57, 58, 92, 93, 62,
                57, 18, 19, 56, 57, 92, 90, 95, 96, 17, 21, 11, 16, 37, 35, 16, 17, 7, 3, 77, 78, 83, 82, 48,
                49, 29, 24, 50, 49, 57, 55, 30, 35, 23, 24, 45, 46, 81, 84, 61, 65, 44, 48, 57, 54, 75, 77, 20,
                21, 4, 5, 80, 81, 59, 60, 85, 87, 55, 50, 69, 70, 67, 68, 97, 98, 70, 73, 79, 78, 52, 53, 71,
                72, 66, 67, 66, 64, 81, 86, 50, 55, 61, 62, 76, 77, 99, 100, 78, 79, 40, 42, 69, 72, 63, 59,
                31, 35, 13, 14, 37, 34, 23, 18, 89, 84, 2, 3, 98, 99, 86, 89, 56, 61, 91, 92, 75, 73, 26, 30,
                39, 44, 71, 66, 73, 74, 25, 26, 47, 48, 12, 13, 8, 9, 65, 66, 24, 25, 29, 30, 70, 71, 3, 4, 17,
                14, 95, 90, 21, 22, 15, 16, 3, 1, 40, 41, 88, 93, 95, 100, 34, 36, 60, 61, 47, 42, 6, 7, 32,
                29, 27, 28, 15, 11, 9, 7, 72, 73, 71, 75, 25, 23, 99, 97, 39, 38, 8, 11, 94, 95, 74, 75, 81,
                82, 55, 56, 63, 64, 42, 43, 51, 52, 34, 32, 87, 88, 90, 91, 32, 33, 64, 63, 79, 80, 38, 39, 86,
                87, 28, 29, 10, 11, 56, 54, 46, 47, 36, 35, 69, 68, 30, 31, 53, 49, 35, 40, 43, 40, 19, 20, 8,
                3, 39, 40, 97, 96, 43, 44, 89, 90, 53, 54, 96, 97, 11, 12, 6, 9, 53, 52, 22, 23, 5, 6, 93, 94,
                37, 36, 41, 43, 62, 63, 48, 53, 64, 59, 26, 27, 41, 42, 14, 12, 45, 40, 33, 34, 34, 35, 84, 85,
                88, 86, 8, 12, 88, 89, 49, 50, 6, 5, 71, 69, 85, 84);
        expect("23 1 6 20 27 28 31 34 35 56 57 58 59 60 61 62 83 84 89 90 91 92 99 100", 100,
                62, 67, 35, 43, 28, 31, 82, 77, 72, 79, 97, 99, 6, 1, 34, 27, 44, 45, 74, 76, 91, 92, 53, 45,
                90, 91, 100, 98, 11, 12, 14, 12, 38, 39, 30, 25, 62, 59, 65, 66, 47, 48, 6, 7, 63, 64, 58, 57,
                71, 70, 71, 78, 43, 36, 32, 33, 89, 90, 62, 63, 59, 60, 75, 76, 17, 18, 83, 84, 99, 98, 56, 57,
                2, 3, 36, 37, 11, 10, 88, 89, 85, 86, 11, 13, 93, 96, 53, 54, 64, 65, 59, 51, 68, 64, 68, 69,
                85, 81, 33, 25, 84, 89, 53, 56, 83, 78, 95, 96, 7, 8, 28, 29, 18, 19, 54, 47, 52, 53, 48, 50,
                93, 99, 9, 14, 98, 93, 97, 98, 12, 11, 38, 44, 27, 28, 65, 60, 35, 27, 67, 68, 43, 44, 70, 71,
                6, 8, 40, 41, 84, 77, 96, 92, 66, 64, 39, 40, 13, 16, 25, 26, 24, 26, 23, 24, 60, 61, 36, 42,
                8, 14, 4, 1, 20, 26, 61, 62, 76, 77, 26, 27, 55, 56, 73, 81, 21, 22, 92, 94, 22, 27, 42, 45,
                66, 67, 72, 73, 45, 46, 51, 52, 34, 35, 82, 83, 72, 76, 21, 20, 4, 5, 14, 15, 10, 11, 15, 20,
                30, 31, 94, 95, 74, 75, 19, 20, 9, 10, 49, 50, 46, 47, 7, 6, 20, 21, 7, 4, 33, 31, 27, 22, 92,
                93, 35, 36, 69, 63, 1, 6, 45, 41, 5, 6, 87, 88, 41, 44, 99, 100, 23, 25, 78, 79, 77, 78, 73,
                74, 50, 51, 13, 14, 70, 78, 67, 75, 37, 38, 57, 58, 10, 4, 54, 52, 82, 76, 98, 96, 79, 81, 76,
                72, 17, 10, 3, 4, 91, 87, 96, 97, 99, 96, 89, 88, 54, 55, 94, 88, 72, 69, 42, 43, 58, 59, 80,
                81, 79, 80, 44, 46, 26, 24, 16, 17, 31, 34, 93, 94, 21, 25, 19, 18, 41, 42, 67, 73, 6, 5, 8,
                15, 84, 85, 45, 43, 31, 32, 15, 16, 24, 25, 12, 13, 1, 2, 64, 72, 71, 72, 6, 14, 69, 70, 56,
                55, 50, 52, 33, 34, 46, 38, 77, 83, 84, 87, 49, 56, 48, 49, 86, 87, 76, 68, 29, 30, 10, 17, 7,
                10, 27, 19, 22, 23, 81, 82, 10, 13, 8, 9, 98, 99, 45, 49);
        expect("33 1 12 13 14 15 16 20 25 26 27 34 35 44 45 46 47 53 54 60 61 73 74 75 76 77 78 80 "
                + "81 82 83 98 99 100", 100,
                43, 42, 55, 50, 51, 52, 78, 80, 14, 15, 71, 72, 73, 74, 38, 39, 82, 83, 71, 66, 67, 62, 33, 34,
                61, 64, 28, 29, 32, 33, 97, 98, 23, 25, 9, 12, 16, 17, 44, 45, 68, 73, 8, 9, 11, 12, 30, 25,
                21, 24, 45, 46, 46, 47, 40, 41, 63, 64, 88, 93, 85, 84, 52, 53, 20, 23, 1, 6, 99, 100, 6, 7,
                74, 75, 69, 72, 69, 70, 60, 61, 65, 67, 98, 99, 63, 67, 31, 32, 70, 71, 83, 88, 30, 31, 36, 40,
                7, 10, 85, 86, 60, 57, 16, 20, 18, 19, 50, 53, 45, 42, 99, 96, 91, 92, 54, 56, 24, 20, 76, 77,
                94, 95, 17, 19, 64, 65, 94, 91, 86, 87, 67, 70, 47, 48, 14, 9, 16, 11, 94, 98, 36, 37, 52, 51,
                20, 21, 46, 43, 20, 15, 93, 97, 91, 90, 78, 79, 54, 55, 90, 94, 61, 62, 53, 54, 29, 30, 56, 57,
                39, 44, 26, 27, 87, 88, 33, 32, 40, 38, 27, 26, 4, 8, 88, 89, 58, 59, 97, 93, 77, 73, 35, 34,
                81, 82, 9, 10, 2, 3, 84, 85, 75, 76, 93, 92, 57, 59, 66, 61, 34, 35, 27, 28, 19, 20, 21, 22,
                43, 39, 41, 42, 89, 94, 15, 13, 39, 40, 59, 60, 96, 91, 19, 17, 55, 56, 43, 44, 92, 93, 66, 67,
                5, 6, 4, 5, 35, 36, 28, 33, 3, 2, 49, 44, 89, 90, 40, 42, 77, 78, 88, 84, 81, 79, 63, 58, 23,
                24, 95, 96, 64, 61, 18, 20, 50, 51, 31, 30, 79, 75, 11, 8, 48, 45, 13, 14, 100, 96, 64, 59, 84,
                82, 7, 4, 49, 50, 83, 84, 8, 4, 54, 50, 92, 91, 68, 69, 80, 81, 94, 96, 24, 25, 72, 73, 17, 18,
                93, 90, 30, 29, 65, 66, 10, 11, 92, 94, 82, 79, 41, 38, 48, 49, 62, 60, 79, 80, 42, 43, 75, 71,
                47, 51, 85, 89, 18, 13, 48, 47, 93, 94, 31, 34, 78, 74, 1, 2, 25, 26, 29, 33, 7, 8, 96, 97, 90,
                91, 3, 4, 62, 63, 12, 13, 29, 25, 87, 86, 57, 58, 27, 32, 64, 69, 37, 38, 14, 11, 15, 16, 91,
                86, 22, 23, 28, 24, 9, 8, 67, 68, 35, 38, 55, 60);
        expect("64 1 2 4 6 7 8 9 10 13 14 15 16 17 18 20 21 23 24 25 27 33 34 39 40 41 42 43 44 45 "
                + "46 48 51 52 55 56 57 59 61 63 66 68 71 72 73 74 75 77 80 81 82 83 84 85 86 87 91 92 93 95 96 97 98 99 100", 100,
                5, 6, 66, 65, 39, 40, 59, 61, 57, 59, 93, 92, 32, 33, 97, 98, 86, 85, 55, 56, 96, 94, 52, 53,
                74, 73, 48, 49, 88, 90, 11, 13, 82, 80, 2, 3, 23, 24, 71, 69, 6, 5, 68, 70, 60, 61, 54, 52, 70,
                71, 62, 60, 40, 41, 41, 42, 69, 67, 13, 14, 61, 63, 45, 46, 72, 73, 92, 90, 38, 39, 34, 35, 12,
                13, 61, 62, 37, 38, 28, 29, 5, 3, 87, 89, 13, 12, 46, 48, 42, 43, 15, 14, 73, 74, 29, 31, 9, 8,
                65, 63, 58, 57, 65, 66, 57, 56, 79, 80, 62, 63, 64, 63, 90, 89, 47, 48, 1, 2, 83, 84, 11, 9,
                58, 59, 20, 21, 29, 30, 20, 18, 89, 90, 29, 28, 41, 39, 84, 85, 70, 69, 31, 30, 16, 14, 14, 13,
                71, 72, 78, 80, 81, 82, 8, 9, 67, 68, 53, 54, 4, 5, 52, 54, 29, 27, 99, 98, 31, 33, 33, 31, 2,
                4, 95, 96, 14, 15, 54, 55, 83, 81, 69, 70, 35, 37, 37, 35, 94, 92, 27, 29, 18, 20, 36, 37, 48,
                47, 19, 18, 50, 51, 43, 41, 36, 35, 16, 17, 51, 52, 34, 36, 21, 23, 89, 91, 28, 30, 100, 99, 4,
                6, 45, 43, 53, 51, 93, 94, 96, 97, 76, 77, 49, 51, 19, 20, 88, 89, 57, 58, 33, 34, 37, 39, 87,
                88, 26, 27, 53, 55, 66, 64, 25, 26, 66, 67, 88, 86, 98, 99, 25, 27, 24, 25, 83, 82, 47, 46, 68,
                67, 30, 32, 6, 7, 21, 22, 48, 50, 27, 28, 34, 32, 99, 100, 43, 44, 4, 3, 63, 61, 7, 8, 17, 18,
                46, 47, 22, 23, 63, 64, 94, 95, 69, 71, 63, 65, 90, 91, 77, 78, 86, 87, 46, 45, 42, 40, 25, 24,
                35, 36, 64, 65, 10, 8, 93, 95, 78, 76, 15, 13, 56, 57, 96, 95, 55, 53, 92, 93, 49, 50, 75, 77,
                32, 30, 44, 45, 9, 10, 51, 50, 58, 56, 68, 69, 21, 19, 64, 66, 18, 19, 5, 4, 3, 4, 31, 32, 66,
                68, 30, 31, 75, 74, 77, 79, 10, 11, 10, 12, 91, 92, 59, 60, 80, 81, 85, 86, 69, 68, 74, 75, 78,
                79, 15, 16, 75, 76, 11, 12, 36, 38, 82, 83);
        expect("2 1 2", 2,
                1, 2);
        Random r = new Random(45);
        for (int t = 0; t < 1_500; t++) {
            int n = 2 + r.nextInt(8), m = 1 + r.nextInt(16);
            int[] ends = new int[2 * m];
            for (int i = 0; i < ends.length; i++) ends[i] = 1 + r.nextInt(n);
            if (goalReachable(n, ends)) check(n, ends);
        }
        for (int t = 0; t < 300; t++) {
            int n = 2 + r.nextInt(8);
            check(n, random(n, r.nextInt(5), 1 + r.nextInt(4), r));
        }
        for (int t = 0; t < 40; t++) {
            int n = 20 + r.nextInt(150);
            check(n, random(n, r.nextInt(n), 2 + r.nextInt(6), r));
        }
        // Largest inputs. Chain; chain with 100,000 flights back; two ways between odd cities; one direct flight.
        int n = 100_000;
        int[] chain = new int[2 * (n - 1)], back = new int[400_000];
        for (int i = 1; i < n; i++) {
            chain[2 * i - 2] = back[2 * i - 2] = i;
            chain[2 * i - 1] = back[2 * i - 1] = i + 1;
        }
        for (int i = n - 1; i < 200_000; i++) {
            back[2 * i] = 1 + r.nextInt(n);
            back[2 * i + 1] = 1 + r.nextInt(back[2 * i]);
        }
        validate(n, chain);
        compare(n, chain, range(1, n, 1));
        validate(n, back);
        compare(n, back, range(1, n, 1));
        int[] direct = Arrays.copyOf(chain, 2 * n);
        direct[2 * n - 2] = 1;
        direct[2 * n - 1] = n;
        validate(n, direct);
        compare(n, direct, "2 1 " + n);
        n = 99_999;
        int[] twoWays = new int[3 * (n - 1)];
        for (int v = 1, at = 0; v < n; v += 2) {
            for (int x : new int[] {v, v + 1, v + 1, v + 2, v, v + 2}) twoWays[at++] = x;
        }
        validate(n, twoWays);
        compare(n, twoWays, range(1, n, 2));
        // The same for the slow rungs, with 1,999 cities
        compare(1_999, Arrays.copyOf(twoWays, 3 * 1_998), range(1, 1_999, 2));
        System.out.println("PASS " + cases + " cases");
    }
}
