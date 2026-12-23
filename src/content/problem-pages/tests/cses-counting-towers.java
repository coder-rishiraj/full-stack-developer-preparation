import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Counting Towers page (run by `npm run problems:verify`).
 * The expected counts come from the rule T(n) = 6 T(n-1) - 7 T(n-2), which no program on the page uses. Up to
 * height 6 this is itself compared with a real enumeration: every set of lines between the cells of the tower
 * is drawn, and the drawings in which all pieces are rectangles are counted.
 * Slow rungs: placing block after block (method "build") only gets n up to 9, and one number per pair of
 * heights (method "count") only gets n up to 100. Larger heights are taken out of their inputs.
 */
class Tests {
    static final int MAX = 1_000_000;
    static final long MOD = 1_000_000_007L;
    static final long[] WANT = new long[MAX + 1];
    static int cases = 0;
    static int limit = MAX;
    static int longest = 100;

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

    /** Counts the drawings: one bit per possible line, n vertical ones and 2 (n - 1) horizontal ones. */
    static int drawings(int n) {
        int found = 0;
        for (int lines = 0; lines < 1 << n + 2 * (n - 1); lines++) {
            int[] piece = new int[2 * n];                   // cell 2 * row + column -> number of its piece
            for (int i = 0; i < 2 * n; i++) piece[i] = i;
            for (int round = 0; round < 2 * n; round++) {   // spread the smallest number over missing lines
                for (int r = 0; r < n; r++) {
                    if ((lines >> r & 1) == 0) join(piece, 2 * r, 2 * r + 1);
                    for (int c = 0; c < 2 && r + 1 < n; c++) {
                        if ((lines >> n + 2 * r + c & 1) == 0) join(piece, 2 * r + c, 2 * r + 2 + c);
                    }
                }
            }
            if (valid(piece, lines, n)) found++;
        }
        return found;
    }

    static void join(int[] piece, int x, int y) {
        piece[x] = piece[y] = Math.min(piece[x], piece[y]);
    }

    /** All pieces are rectangles, and no line runs through the inside of a piece. */
    static boolean valid(int[] piece, int lines, int n) {
        for (int r = 0; r < n; r++) {
            if ((lines >> r & 1) == 1 && piece[2 * r] == piece[2 * r + 1]) return false;
            for (int c = 0; c < 2 && r + 1 < n; c++) {
                if ((lines >> n + 2 * r + c & 1) == 1 && piece[2 * r + c] == piece[2 * r + 2 + c]) return false;
            }
        }
        for (int p = 0; p < 2 * n; p++) {
            int cells = 0, top = -1, bottom = n, left = 2, right = -1;
            for (int i = 0; i < 2 * n; i++) {
                if (piece[i] != p) continue;
                cells++;
                top = Math.max(top, i / 2);
                bottom = Math.min(bottom, i / 2);
                left = Math.min(left, i % 2);
                right = Math.max(right, i % 2);
            }
            if (cells > 0 && cells != (top - bottom + 1) * (right - left + 1)) return false;
        }
        return true;
    }

    static void check(int... heights) throws Exception {
        if (heights.length < 1 || heights.length > 100) throw new IllegalStateException("bad t");
        List<Integer> asked = new ArrayList<>();
        for (int n : heights) {
            if (n < 1 || n > MAX) throw new IllegalStateException("bad n: " + n);
            if (n <= limit && asked.size() < longest) asked.add(n);
        }
        if (asked.isEmpty()) return;
        StringBuilder in = new StringBuilder().append(asked.size()).append('\n');
        for (int n : asked) in.append(n).append('\n');
        String[] got = run(in.toString()).trim().split("\\s+");
        if (got.length != asked.size()) throw new AssertionError("expected " + asked.size() + " numbers, got " + got.length);
        for (int i = 0; i < got.length; i++) {
            if (!got[i].equals("" + WANT[asked.get(i)])) {
                throw new AssertionError("n = " + asked.get(i) + ": expected " + WANT[asked.get(i)] + " but got " + got[i]);
            }
        }
        cases++;
    }

    static void expect(int n, long want) throws Exception {
        if (WANT[n] != want) throw new IllegalStateException("bad expected value for " + n);
        check(n);
    }

    static void refuse(int... heights) throws Exception {
        try {
            check(heights);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("build")) limit = 9;
            if (m.getName().equals("count")) {
                limit = 100;
                longest = 20;
            }
        }
        WANT[1] = 2;
        WANT[2] = 8;
        for (int n = 3; n <= MAX; n++) WANT[n] = Math.floorMod(6 * WANT[n - 1] - 7 * WANT[n - 2], MOD);
        for (int n = 1; n <= 6; n++) {
            if (drawings(n) != WANT[n]) throw new IllegalStateException("the references differ for " + n);
        }
        refuse();
        refuse(0);
        refuse(-4);
        refuse(MAX + 1);
        refuse(new int[101]);

        // Examples, dry runs, edge cases, and numbers from the official tests
        check(2, 6, 1337);
        check(1, 3);
        check(2, 6);
        long[] first = {2, 8, 34, 148, 650, 2864, 12634, 55756, 246098, 1086296, 4795090, 21166468, 93433178,
            412433792, 820570499, 36386436, 474325165, 591245924};
        for (int n = 1; n <= first.length; n++) expect(n, first[n - 1]);
        expect(100, 293714966);
        expect(1337, 640403945);
        expect(999_999, 802200023);
        expect(MAX, 211059306);
        expect(996_306, 87350005);

        int[] start = new int[100], same = new int[100], mixed = new int[100];
        Random random = new Random(2413);
        for (int i = 0; i < 100; i++) {
            start[i] = i + 1;
            same[i] = MAX;
            mixed[i] = 1 + random.nextInt(MAX);
        }
        check(start);
        check(same);                                        // the hardest input
        check(mixed);
        for (int t = 0; t < 20; t++) check(1 + random.nextInt(9), 1 + random.nextInt(100), 1 + random.nextInt(3_000));
        System.out.println("PASS " + cases + " cases");
    }
}
